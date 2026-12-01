package com.carrental.booking.adapter.out.persistence;

import com.carrental.PostgresTestConfiguration;
import com.carrental.booking.application.port.out.*;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.booking.application.view.BookingDisplay;
import com.carrental.booking.adapter.in.rest.client.response.BookingResponse;
import com.carrental.booking.domain.*;
import com.carrental.shared.sql.*;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import static com.carrental.booking.domain.BookingTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/** V019 trên PostgreSQL thật; dữ liệu ngân hàng giả, mọi thay đổi test rollback. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional
class BookingPaymentTermsPersistenceIntegrationTest {
    @Autowired WriteBookingPort writes;
    @Autowired ReadBookingPort reads;
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sql;
    @Autowired Environment environment;

    @Test void roundTripsExactTermsThroughReadExpiryAndCancellation() {
        var terms = new BookingPaymentTerms("LOCAL-TEST-BANK", "0000123456", "LOCAL TEST COMPANY", Duration.parse("PT37M0.123456789S"));
        var value = copy(booking(), Optional.of(terms)); assertTrue(writes.insert(value));
        assertEquals(value, reads.loadOwned(value.code(), value.customerAccountCode()).orElseThrow());
        assertEquals(value, reads.loadForExpiry(value.code()).orElseThrow());
        assertTrue(writes.cancelPendingByCustomer(value.cancel(CREATED.plusSeconds(60))));
        var stored = reads.loadOwned(value.code(), value.customerAccountCode()).orElseThrow();
        assertEquals(Optional.of(terms), stored.paymentTerms());
        assertEquals(BookingStatus.CANCELLED, stored.status());
        assertTrue(reads.loadOwned(value.code(), "TK-OTHER1").isEmpty());
    }

    @Test void legacyBookingRemainsReadableAndCancellableWithoutInventedBank() {
        var value = copy(booking(), Optional.empty()); assertTrue(writes.insert(value));
        var stored = reads.loadOwned(value.code(), value.customerAccountCode()).orElseThrow();
        assertTrue(stored.paymentTerms().isEmpty());
        assertNull(BookingResponse.fromDisplay(new BookingDisplay<>(BookingDetail.fromBooking(stored), null, null)).depositTransfer());
        assertNull(BookingResponse.fromDisplay(new BookingDisplay<>(BookingDetail.fromCreatedSnapshot(stored), null, null)).depositTransfer());
        assertTrue(writes.cancelPendingByCustomer(stored.cancel(CREATED.plusSeconds(60))));
        assertTrue(reads.loadForExpiry(value.code()).orElseThrow().paymentTerms().isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = {"company_bank_code", "company_account_number", "company_account_holder", "declared_hold_duration_seconds"})
    void rejectsPartiallyMissingSnapshot(String field) { invalid(field, null); }

    @ParameterizedTest @CsvSource({"company_bank_code,' '", "company_account_number,' '", "company_account_holder,' '",
            "declared_hold_duration_seconds,0", "declared_hold_duration_seconds,-1", "declared_hold_duration_seconds,NaN",
            "declared_hold_duration_seconds,Infinity", "declared_hold_duration_seconds,0.0000000001"})
    void rejectsInvalidSnapshot(String field, String value) { invalid(field, value); }

    @ParameterizedTest @ValueSource(strings = {"company_bank_code", "company_account_number", "company_account_holder", "declared_hold_duration_seconds"})
    void rejectsChangingFrozenPaymentTerms(String field) {
        // Phép thử đảo: chỉ bỏ comment trong Testcontainers, chạy riêng method rồi khôi phục.
        // jdbc.getJdbcTemplate().execute("DROP TRIGGER trg_booking_snapshot_immutable ON booking.booking");
        writes.insert(booking());
        String replacement = field.equals("declared_hold_duration_seconds") ? "43201" : "'LOCAL-CHANGED'";
        var error = assertThrows(SensitiveSqlFailure.class, () -> SensitiveSql.execute(() -> jdbc.update(
                "UPDATE booking.booking SET " + field + "=" + replacement + " WHERE code=:code", Map.of("code", booking().code()))));
        assertEquals("23514", error.sqlState()); assertEquals("chk_booking_snapshot_immutable", error.constraint());
    }

    @Test void concealsCompanyAccountInSqlBindsAndConstraintErrors() {
        var root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        var binds = (Logger) LoggerFactory.getLogger("org.springframework.jdbc.core.StatementCreatorUtils");
        var previous = binds.getLevel();
        var logs = new ListAppender<ILoggingEvent>(); logs.setContext(root.getLoggerContext()); logs.start(); root.addAppender(logs);
        binds.setLevel(Level.TRACE);
        try {
            writes.insert(booking()); assertTrue(reads.loadForExpiry(booking().code()).isPresent());
            assertTrue(reads.loadOwned(booking().code(), booking().customerAccountCode()).isPresent());
            var duplicate = BookingPersistenceFixtures.booking("BANK02", booking().customerAccountCode(), CREATED);
            var failure = assertThrows(PendingBookingExistsException.class, () -> writes.insert(duplicate));
            var safe = assertInstanceOf(SensitiveSqlFailure.class, failure.getCause());
            assertEquals("23505", safe.sqlState()); assertEquals("uq_booking_pending_customer", safe.constraint());
            assertNull(safe.getCause());
            for (var event : logs.list) {
                String text = event.getFormattedMessage();
                if (event.getThrowableProxy() != null) text += ThrowableProxyUtil.asString(event.getThrowableProxy());
                assertFalse(text.contains("0000123456"), "Full bank account leaked");
            }
            var p6 = logs.list.stream().filter(event -> event.getLoggerName().equals("p6spy")).toList();
            if (environment.acceptsProfiles(Profiles.of("sql-log"))) {
                assertFalse(p6.isEmpty());
                assertTrue(p6.stream().allMatch(event -> event.getFormattedMessage().contains("[REDACTED sensitive SQL]")));
            } else assertTrue(p6.isEmpty());
        } finally { binds.setLevel(previous); root.detachAppender(logs); logs.stop(); }
    }

    private void invalid(String field, Object value) {
        var params = BookingDatabaseFixtures.header().addValue("company_bank_code", "LOCAL-TEST-BANK")
                .addValue("company_account_number", "0000123456").addValue("company_account_holder", "LOCAL TEST COMPANY")
                .addValue("declared_hold_duration_seconds", "43200").addValue(field, value);
        var error = assertThrows(SensitiveSqlFailure.class, () -> SensitiveSql.execute(() -> jdbc.queryForObject(
                sql.load("sql/booking/insert_booking_payment_terms_for_test.sql"), params, Long.class)));
        assertEquals("23514", error.sqlState()); assertEquals("chk_booking_payment_terms", error.constraint());
    }

    private Booking copy(Booking value, Optional<BookingPaymentTerms> terms) {
        return new Booking(value.code(), value.customerAccountCode(), value.quoteCode(), value.vehicleCode(), value.branchCode(),
                value.reservationCode(), value.startAt(), value.endAt(), value.rentalType(), value.driveMode(), value.pickupMethod(),
                value.price(), value.rentalTerms(), value.holdExpiresAt(), value.status(), value.createdAt(), value.statusChangedAt(), terms, value.initialHoldExpiresAt(), value.depositDeclaredAt());
    }
}
