package com.carrental.availability.application.service;

import com.carrental.PostgresTestConfiguration;
import com.carrental.availability.api.AvailabilityDirectory;
import com.carrental.availability.api.HoldExpiryResult;
import com.carrental.availability.application.port.out.ReadReservationPort;
import com.carrental.availability.application.port.out.WriteReservationPort;
import com.carrental.availability.domain.Reservation;
import com.carrental.availability.domain.ReservationKind;
import com.carrental.availability.domain.ReservationPeriod;
import com.carrental.availability.domain.ReservationStatus;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.sql.SqlLoader;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** BR-238: cổng thật, PostgreSQL thật, transaction riêng từng lời gọi; không dùng CSDL local. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReservationHoldExtensionIntegrationTest {
    private static final Instant NOW = Instant.parse("2030-10-01T03:00:00Z");
    private static final Instant CREATED = NOW.minusSeconds(1800);
    private static final Duration DURATION = Duration.ofHours(12);
    private static final ReservationPeriod PERIOD = ReservationPeriod.finite(NOW.plusSeconds(86400), NOW.plusSeconds(100000));
    private static final AtomicLong SEQUENCE = new AtomicLong();
    @Autowired private AvailabilityDirectory availability;
    @Autowired private ReadReservationPort reads;
    @Autowired private WriteReservationPort writes;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private NamedParameterJdbcTemplate jdbc;
    @Autowired private SqlLoader sql;

    @Test void extendsExactlyOnceWithoutChangingRentalPeriodOrStatus() {
        var original = seed(ReservationStatus.HELD, NOW.plusSeconds(60));
        var declared = NOW.plusNanos(999);
        var duration = Duration.ofMinutes(47).plusNanos(1001);
        var expected = NOW.plusSeconds(47 * 60).plusNanos(2000);
        assertEquals(expected, availability.extendHold(original.code(), declared, duration).orElseThrow());
        assertEquals(NOW, marker(original));
        assertTrue(availability.extendHold(original.code(), NOW.plusSeconds(1), DURATION).isEmpty());
        assertStored(original, ReservationStatus.HELD, expected, CREATED);
        assertEquals(Set.of(original.vehicleId()), reads.findBusyVehicleIds(PERIOD, List.of(original.vehicleId())));
    }

    @Test void oldDeadlineCannotReleaseExtendedHoldButNewDeadlineCan() {
        var original = seed(ReservationStatus.HELD, NOW.plusSeconds(1));
        var deadline = availability.extendHold(original.code(), NOW, DURATION).orElseThrow();
        assertEquals(HoldExpiryResult.NOT_ELIGIBLE, availability.expireHold(original.code(), original.holdExpiresAt()));
        assertEquals(HoldExpiryResult.NOT_ELIGIBLE, availability.expireHold(original.code(), deadline.minusNanos(1)));
        assertEquals(HoldExpiryResult.RELEASED, availability.expireHold(original.code(), deadline));
        assertStored(original, ReservationStatus.RELEASED, deadline, deadline);
        assertEquals(NOW, marker(original));
    }

    @ParameterizedTest @ValueSource(longs = {-1, 0, 1})
    void enforcesExclusiveExpiryBoundaryWithoutRoundingUp(long nanos) {
        var original = seed(ReservationStatus.HELD, NOW);
        var result = availability.extendHold(original.code(), NOW.plusNanos(nanos), DURATION);
        assertEquals(nanos < 0, result.isPresent());
        if (nanos >= 0) assertStored(original, ReservationStatus.HELD, NOW, CREATED);
    }

    @ParameterizedTest @EnumSource(value = ReservationStatus.class, names = "HELD", mode = EnumSource.Mode.EXCLUDE)
    void neverExtendsOtherStatuses(ReservationStatus status) {
        var original = seed(status, NOW.plusSeconds(60));
        assertTrue(availability.extendHold(original.code(), NOW, DURATION).isEmpty());
        assertStored(original, status, original.holdExpiresAt(), CREATED);
        assertNull(marker(original));
    }

    @Test void rejectsBeforeCreationAndReportsMissingCode() {
        var original = seed(ReservationStatus.HELD, NOW.plusSeconds(60));
        assertTrue(availability.extendHold(original.code(), CREATED.minusNanos(1), DURATION).isEmpty());
        assertNull(marker(original));
        assertEquals(ErrorCode.RESERVATION_NOT_FOUND, assertThrows(DomainException.class,
                () -> availability.extendHold("KL-MISS99", NOW, DURATION)).errorCode());
    }

    @Test void outerRollbackRestoresBothDeadlineAndOneTimeMarker() {
        var original = seed(ReservationStatus.HELD, NOW.plusSeconds(60));
        var failure = new IllegalStateException("Simulated booking write failure");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> tx().executeWithoutResult(status -> {
            assertTrue(availability.extendHold(original.code(), NOW, DURATION).isPresent()); throw failure;
        })));
        assertStored(original, ReservationStatus.HELD, original.holdExpiresAt(), CREATED);
        assertNull(marker(original));
        assertTrue(availability.extendHold(original.code(), NOW, DURATION).isPresent());
    }

    @ParameterizedTest @ValueSource(strings = {"clear", "timestamp", "deadline"})
    void databaseRejectsResetOrRewriteOfExtension(String damage) {
        var original = seed(ReservationStatus.HELD, NOW.plusSeconds(60));
        var deadline = availability.extendHold(original.code(), NOW, DURATION).orElseThrow();
        var declared = damage.equals("clear") ? null : damage.equals("timestamp") ? NOW.plusSeconds(1) : NOW;
        assertConstraint(original, declared, damage.equals("deadline") ? deadline.plusSeconds(1) : deadline);
        assertEquals(NOW, marker(original));
        assertStored(original, ReservationStatus.HELD, deadline, CREATED);
    }

    @ParameterizedTest @ValueSource(strings = {"late", "before", "missing-marker", "released"})
    void databaseRejectsBypassingExtensionPreconditions(String damage) {
        var original = seed(damage.equals("released") ? ReservationStatus.RELEASED : ReservationStatus.HELD, NOW);
        Instant declared = switch (damage) {
            case "late" -> NOW;
            case "before" -> CREATED.minusSeconds(1);
            case "missing-marker" -> null;
            default -> NOW.minusSeconds(1);
        };
        assertConstraint(original, declared, NOW.plus(DURATION));
        assertNull(marker(original));
    }

    /**
     * Hai kết nối cùng thấy chưa gia hạn; SQL kiểm lại sau chờ khoá dòng nên chỉ một thành công.
     * Đảo: tạm bỏ AND hold_extended_at IS NULL trong extend_hold.sql, chạy method này sẽ đỏ
     * vì cả hai lời gọi cùng báo thành công. Khôi phục SQL ngay sau thử.
     */
    @Test void simultaneousDeclarationsHaveOneWinner() throws Exception {
        var original = seed(ReservationStatus.HELD, NOW.plusSeconds(60));
        var gate = new CyclicBarrier(2);
        var connections = java.util.concurrent.ConcurrentHashMap.<Integer>newKeySet();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = java.util.stream.IntStream.range(0, 2).mapToObj(index -> pool.submit(() -> tx().execute(status -> {
                connections.add(connectionId());
                assertNull(marker(original));
                try { gate.await(10, TimeUnit.SECONDS); } catch (Exception failure) { throw new IllegalStateException(failure); }
                return availability.extendHold(original.code(), NOW, DURATION).isPresent();
            }))).toList();
            var outcomes = List.of(tasks.get(0).get(20, TimeUnit.SECONDS), tasks.get(1).get(20, TimeUnit.SECONDS));
            assertEquals(2, connections.size());
            assertEquals(1, outcomes.stream().filter(Boolean::booleanValue).count());
        }
        assertStored(original, ReservationStatus.HELD, NOW.plus(DURATION), CREATED);
    }

    /**
     * Thật sự chờ cùng khoá dòng: kiểm pg_blocking_pids trước khi cho transaction đầu commit.
     * Hai thứ tự đều chạy, không trông vào sleep hoặc xác suất tranh chấp.
     * Đảo: bỏ điều kiện hold_expires_at <= :expiredAt ở release_expired_hold.sql;
     * case extensionFirst=true phải đỏ vì job nhả cả hạn vừa gia hạn. Khôi phục SQL ngay sau thử.
     */
    @ParameterizedTest @ValueSource(booleans = {true, false})
    void declarationAndExpiryRecheckAfterRowLock(boolean extensionFirst) throws Exception {
        var original = seed(ReservationStatus.HELD, NOW);
        var written = new CountDownLatch(1);
        var commit = new CountDownLatch(1);
        var secondConnected = new CountDownLatch(1);
        var firstPid = new AtomicInteger(); var secondPid = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> tx().execute(status -> {
                firstPid.set(connectionId());
                boolean result = perform(original, extensionFirst);
                written.countDown(); await(commit); return result;
            }));
            try {
                assertTrue(written.await(10, TimeUnit.SECONDS));
                var second = pool.submit(() -> tx().execute(status -> {
                    secondPid.set(connectionId()); secondConnected.countDown(); return perform(original, !extensionFirst);
                }));
                assertTrue(secondConnected.await(10, TimeUnit.SECONDS));
                assertNotEquals(firstPid.get(), secondPid.get());
                long stop = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                boolean blocked = false;
                do {
                    blocked = Boolean.TRUE.equals(jdbc.queryForObject(sql.load("sql/availability/read_hold_extension_wait_for_test.sql"),
                            new MapSqlParameterSource("pid", secondPid.get()), Boolean.class));
                    if (!blocked) Thread.sleep(10);
                } while (!blocked && System.nanoTime() < stop);
                assertTrue(blocked, "Second operation must really wait on the first transaction");
                commit.countDown();
                assertTrue(first.get(20, TimeUnit.SECONDS));
                assertFalse(second.get(20, TimeUnit.SECONDS));
            } finally { commit.countDown(); }
        }
        var declared = NOW.minusNanos(1).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        assertStored(original, extensionFirst ? ReservationStatus.HELD : ReservationStatus.RELEASED,
                extensionFirst ? declared.plus(DURATION) : NOW, extensionFirst ? CREATED : NOW);
        assertEquals(extensionFirst ? declared : null, marker(original));
    }

    private boolean perform(Reservation original, boolean extension) {
        return extension ? availability.extendHold(original.code(), NOW.minusNanos(1), DURATION).isPresent()
                : availability.expireHold(original.code(), NOW) == HoldExpiryResult.RELEASED;
    }
    private void await(CountDownLatch latch) {
        try { if (!latch.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for commit"); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new IllegalStateException(failure); }
    }
    private int connectionId() {
        return jdbc.getJdbcTemplate().queryForObject(sql.load("sql/availability/read_connection_for_single_expiry_test.sql"), Integer.class);
    }
    private Instant marker(Reservation original) {
        var value = jdbc.queryForObject(sql.load("sql/availability/read_hold_extension_for_test.sql"),
                new MapSqlParameterSource("code", original.code()), OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
    private void assertConstraint(Reservation original, Instant declared, Instant deadline) {
        var params = new MapSqlParameterSource("code", original.code())
                .addValue("declaredAt", declared == null ? null : declared.atOffset(ZoneOffset.UTC))
                .addValue("deadline", deadline.atOffset(ZoneOffset.UTC));
        var failure = assertThrows(DataIntegrityViolationException.class, () -> tx().executeWithoutResult(status ->
                jdbc.update(sql.load("sql/availability/damage_hold_extension_for_test.sql"), params)));
        var cause = assertInstanceOf(PSQLException.class, failure.getMostSpecificCause());
        assertEquals("23514", cause.getSQLState());
        assertEquals("chk_reservation_hold_extension_once", cause.getServerErrorMessage().getConstraint());
    }
    private TransactionTemplate tx() { return new TransactionTemplate(transactions); }
    private Reservation seed(ReservationStatus status, Instant expiry) {
        long sequence = SEQUENCE.incrementAndGet();
        String suffix = String.format(Locale.ROOT, "%06d", sequence);
        boolean operational = status == ReservationStatus.BLOCKED;
        var reservation = Reservation.restore("KL-" + suffix, 9_200_000_000_000L + sequence, PERIOD,
                operational ? ReservationKind.MAINTENANCE : ReservationKind.RENTAL, status,
                operational ? null : "DT-3010-" + suffix, "Extension fixture", operational ? null : expiry, CREATED, CREATED);
        tx().executeWithoutResult(transaction -> assertTrue(writes.insert(reservation).isPresent()));
        return reservation;
    }
    private void assertStored(Reservation original, ReservationStatus status, Instant deadline, Instant changedAt) {
        var actual = reads.loadAggregate(original.code()).orElseThrow();
        assertEquals(status, actual.status()); assertEquals(deadline, actual.holdExpiresAt());
        assertEquals(original.period(), actual.period()); assertEquals(original.vehicleId(), actual.vehicleId());
        assertEquals(original.kind(), actual.kind()); assertEquals(original.bookingCode(), actual.bookingCode());
        assertEquals(original.createdAt(), actual.createdAt()); assertEquals(changedAt, actual.statusChangedAt());
    }
}
