package com.carrental.availability.adapter.out.persistence;

import com.carrental.availability.domain.HoldExtension;
import com.carrental.shared.sql.SqlLoader;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** BR-238/backend-guideline §3: UPDATE RETURNING đi qua savepoint/retry, giữ nguyên lỗi hạ tầng. */
class ReservationExtensionWriteAdapterTest {
    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final List<SimpleTransactionStatus> statuses = new ArrayList<>();
    private final SqlLoader loader = new SqlLoader();
    private final String sql = loader.load(ReservationSqlPaths.EXTEND_HOLD);
    private final HoldExtension extension = new HoldExtension(Instant.parse("2030-10-01T00:00:00Z"), Instant.parse("2030-10-01T12:00:00Z"));
    private ReservationWriteAdapter adapter;

    @BeforeEach void setUp() {
        when(transactions.getTransaction(any())).thenAnswer(call -> {
            assertEquals(TransactionDefinition.PROPAGATION_NESTED, call.<TransactionDefinition>getArgument(0).getPropagationBehavior());
            var status = new SimpleTransactionStatus(); statuses.add(status); return status;
        });
        adapter = new ReservationWriteAdapter(jdbc, loader, transactions);
    }
    @Test void returnsStoredDeadlineAndBindsBothTimes() {
        var stored = extension.holdExpiresAt().plusSeconds(1).atOffset(ZoneOffset.UTC);
        when(jdbc.queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class))).thenReturn(List.of(stored));
        assertEquals(stored.toInstant(), adapter.extendHold("KL-EXT001", extension).orElseThrow());
        var capture = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc).queryForList(eq(sql), capture.capture(), eq(OffsetDateTime.class));
        assertEquals("KL-EXT001", capture.getValue().getValue("code"));
        assertEquals(extension.declaredAt().atOffset(ZoneOffset.UTC), capture.getValue().getValue("declaredAt"));
        assertEquals(extension.holdExpiresAt().atOffset(ZoneOffset.UTC), capture.getValue().getValue("holdExpiresAt"));
    }
    @Test void handlesEmptyAndRejectsMalformedReturning() {
        when(jdbc.queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class)))
                .thenReturn(List.of(), java.util.Collections.singletonList(null), List.of(OffsetDateTime.now(), OffsetDateTime.now()));
        assertTrue(adapter.extendHold("KL-EXT001", extension).isEmpty());
        assertThrows(DataRetrievalFailureException.class, () -> adapter.extendHold("KL-EXT001", extension));
        assertThrows(IncorrectResultSizeDataAccessException.class, () -> adapter.extendHold("KL-EXT001", extension));
    }
    @ParameterizedTest @ValueSource(ints = {1, 2})
    void rollsBackBeforeRetryWithIdenticalParameters(int failures) {
        int[] attempts = {0};
        when(jdbc.queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class))).thenAnswer(call -> {
            if (attempts[0]++ < failures) throw failure("40P01");
            return List.of(extension.holdExpiresAt().atOffset(ZoneOffset.UTC));
        });
        assertTrue(adapter.extendHold("KL-EXT001", extension).isPresent());
        var order = inOrder(transactions, jdbc);
        for (int index = 0; index <= failures; index++) {
            order.verify(transactions).getTransaction(any());
            order.verify(jdbc).queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class));
            if (index < failures) order.verify(transactions).rollback(statuses.get(index));
            else order.verify(transactions).commit(statuses.get(index));
        }
        order.verifyNoMoreInteractions();
        var capture = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc, times(failures + 1)).queryForList(eq(sql), capture.capture(), eq(OffsetDateTime.class));
        capture.getAllValues().forEach(value -> assertSame(capture.getValue(), value));
    }
    @Test void throwsFirstDeadlockAfterExactlyThreeAttempts() {
        var first = failure("40P01");
        var second = failure("40P01");
        var third = failure("40P01");
        when(jdbc.queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class)))
                .thenThrow(first, second, third);
        assertSame(first, assertThrows(DataAccessException.class, () -> adapter.extendHold("KL-EXT001", extension)));
        verify(jdbc, times(3)).queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class));
        statuses.forEach(status -> verify(transactions).rollback(status));
    }
    @ParameterizedTest @ValueSource(strings = {"55P03", "23P01", "40001", "08006"})
    void doesNotRetryOtherFailures(String state) {
        var error = failure(state);
        when(jdbc.queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class))).thenThrow(error);
        assertSame(error, assertThrows(DataAccessException.class, () -> adapter.extendHold("KL-EXT001", extension)));
        verify(jdbc).queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class));
    }
    @Test void doesNotInferDeadlockFromNonPostgresException() {
        var error = new PessimisticLockingFailureException("40P01", new SQLException("deadlock", "40P01"));
        when(jdbc.queryForList(eq(sql), any(SqlParameterSource.class), eq(OffsetDateTime.class))).thenThrow(error);
        assertSame(error, assertThrows(DataAccessException.class, () -> adapter.extendHold("KL-EXT001", extension)));
        assertEquals(1, statuses.size());
    }
    private DataAccessException failure(String state) {
        var cause = mock(PSQLException.class); when(cause.getSQLState()).thenReturn(state);
        return new PessimisticLockingFailureException("Database failure", cause);
    }
}
