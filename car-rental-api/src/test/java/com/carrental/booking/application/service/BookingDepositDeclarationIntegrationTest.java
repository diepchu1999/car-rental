package com.carrental.booking.application.service;

import com.carrental.PostgresTestConfiguration;
import com.carrental.availability.api.AvailabilityDirectory;
import com.carrental.availability.api.Period;
import com.carrental.booking.application.command.*;
import com.carrental.booking.application.port.in.*;
import com.carrental.booking.application.port.out.*;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.booking.domain.Booking;
import com.carrental.identity.api.BankAccountDirectory;
import com.carrental.identity.api.CallerRef;
import com.carrental.identity.adapter.in.internal.ServiceCallerTestScope;
import com.carrental.shared.error.*;
import com.carrental.shared.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static com.carrental.booking.domain.BookingTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Use case, hai schema và transaction thật; cổng ngân hàng được phủ thật qua HTTP ở BookingApiIntegrationTest. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "car-rental.availability.hold-duration=PT37M")
@Import(PostgresTestConfiguration.class)
class BookingDepositDeclarationIntegrationTest {
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final Instant DECLARED = CREATED.plusSeconds(60);
    @Autowired DeclareDepositUseCase declarations;
    @Autowired CancelBookingUseCase cancellations;
    @Autowired ExpireBookingHoldUseCase expirations;
    @Autowired AvailabilityDirectory availability;
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sql;
    @Autowired PlatformTransactionManager transactions;
    @MockitoSpyBean ReadBookingPort reads;
    @MockitoSpyBean WriteBookingPort writes;
    @MockitoBean BankAccountDirectory banks;
    @MockitoBean(name = "applicationClock") Clock clock;
    @BeforeEach void setup() {
        when(clock.instant()).thenReturn(CREATED);
        when(clock.getZone()).thenReturn(ZoneId.of("Asia/Ho_Chi_Minh"));
        when(banks.exists(anyString())).thenReturn(true);
    }
    @Test void commitsBothDeadlinesAndKeepsOriginalReplay() {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED);
        var result = declare(b);
        assertEquals(DECLARED.plus(Duration.ofHours(12)), result.holdExpiresAt());
        assertEquals(Optional.of(DECLARED), result.depositDeclaredAt());
        assertState(b, DECLARED, "PENDING_PAYMENT", "HELD");
        assertEquals(BookingDetail.fromCreatedSnapshot(b), BookingDetail.fromCreatedSnapshot(stored(b)));
        assertCode(ErrorCode.DEPOSIT_ALREADY_DECLARED, () -> declare(b));
        assertState(b, DECLARED, "PENDING_PAYMENT", "HELD");
    }
    @Test void bankRequiredAndOwnerIsolationBeforeAnyWrite() {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED);
        when(banks.exists(b.customerAccountCode())).thenReturn(false);
        assertCode(ErrorCode.BANK_ACCOUNT_REQUIRED, () -> declare(b));
        try (var scope = ServiceCallerTestScope.open(new CallerRef("TK-OTHER1", Set.of("CUSTOMER"), null))) {
            assertCode(ErrorCode.BOOKING_NOT_FOUND, () -> declarations.declare(new DeclareDepositCommand(b.code())));
        }
        try (var scope = ServiceCallerTestScope.admin()) {
            assertCode(ErrorCode.ACCESS_DENIED, () -> declarations.declare(new DeclareDepositCommand(b.code())));
        }
        assertState(b, null, "PENDING_PAYMENT", "HELD");
    }
    @Test void rejectsExactExpiryWithoutExtendingEitherSchema() {
        var b = fixture(); when(clock.instant()).thenReturn(b.holdExpiresAt());
        assertCode(ErrorCode.HOLD_EXPIRED, () -> declare(b));
        assertState(b, null, "PENDING_PAYMENT", "HELD");
    }
    @Test void failureAfterRealBookingWriteRollsBackBothSchemas() {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED);
        doAnswer(call -> { call.callRealMethod(); throw new IllegalStateException("Injected after booking write"); })
                .when((WriteBookingPort) org.springframework.test.util.AopTestUtils.getUltimateTargetObject(writes)).declareDeposit(any());
        assertThrows(IllegalStateException.class, () -> declare(b));
        assertState(b, null, "PENDING_PAYMENT", "HELD");
        doCallRealMethod().when((WriteBookingPort) org.springframework.test.util.AopTestUtils.getUltimateTargetObject(writes)).declareDeposit(any());
        declare(b); assertState(b, DECLARED, "PENDING_PAYMENT", "HELD");
    }
    @Test void outerRollbackAlsoRestoresBothSchemas() {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED);
        new TransactionTemplate(transactions).executeWithoutResult(tx -> { declare(b); tx.setRollbackOnly(); });
        assertState(b, null, "PENDING_PAYMENT", "HELD");
    }
    @Test void twoConnectionsDeclareExactlyOnce() throws Exception {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED);
        var ready = new CyclicBarrier(2); Set<Integer> connections = ConcurrentHashMap.newKeySet();
        doAnswer(call -> {
            connections.add(jdbc.queryForObject(sql.load("sql/booking/read_connection_for_cancellation_test.sql"), Map.of(), Integer.class));
            ready.await(10, TimeUnit.SECONDS); return call.callRealMethod();
        }).when((ReadBookingPort) org.springframework.test.util.AopTestUtils.getUltimateTargetObject(reads)).loadOwnedForUpdate(b.code(), b.customerAccountCode());
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> outcome(() -> declare(b)));
            var second = pool.submit(() -> outcome(() -> declare(b)));
            var results = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertEquals(2, connections.size());
            assertEquals(1, results.stream().filter(BookingDetail.class::isInstance).count());
            assertEquals(ErrorCode.DEPOSIT_ALREADY_DECLARED, assertInstanceOf(DomainException.class,
                    results.stream().filter(DomainException.class::isInstance).findFirst().orElseThrow()).errorCode());
        }
        assertState(b, DECLARED, "PENDING_PAYMENT", "HELD");
    }
    @Test void cancellationAfterDeclarationKeepsNewExpiryAndReleasesHold() {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED); declare(b);
        try (var scope = customer(b)) {
            assertEquals(DECLARED.plus(Duration.ofHours(12)), cancellations.cancel(new CancelBookingCommand(b.code())).holdExpiresAt());
        }
        assertState(b, DECLARED, "CANCELLED", "RELEASED");
    }
    @Test void sweepUsesExtendedDeadlineIncludingExactBoundary() {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED); declare(b);
        assertFalse(expirations.expire(expiry(b, b.initialHoldExpiresAt())));
        assertState(b, DECLARED, "PENDING_PAYMENT", "HELD");
        assertTrue(expirations.expire(expiry(b, DECLARED.plus(Duration.ofHours(12)))));
        assertState(b, DECLARED, "CANCELLED", "RELEASED");
    }
    /** Hai thứ tự khoá thật: worker thua đợi transaction đầu; không thể nhả hạn mới từ snapshot cũ. */
    @ParameterizedTest @ValueSource(booleans = {true, false})
    void declarationAndExpiryRace(boolean declarationFirst) throws Exception {
        var b = fixture(); when(clock.instant()).thenReturn(declarationFirst ? DECLARED : b.holdExpiresAt());
        var locked = new CountDownLatch(1); var release = new CountDownLatch(1); var secondStarted = new CountDownLatch(1);
        if (!declarationFirst) {
            // Expiry dùng REQUIRES_NEW: giữ khoá bên trong transaction đó, không ở transaction bao ngoài.
            doAnswer(call -> {
                Object result = call.callRealMethod(); locked.countDown(); await(release); return result;
            }).when((WriteBookingPort) org.springframework.test.util.AopTestUtils.getUltimateTargetObject(writes))
                    .cancelExpiredPending(any());
        }
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> new TransactionTemplate(transactions).execute(tx -> {
                Object result = declarationFirst ? declare(b) : expirations.expire(expiry(b, b.holdExpiresAt()));
                locked.countDown(); await(release); return result;
            }));
            assertTrue(locked.await(10, TimeUnit.SECONDS));
            var second = pool.submit(() -> { secondStarted.countDown(); return outcome(() -> declarationFirst
                    ? expirations.expire(expiry(b, b.holdExpiresAt())) : declare(b)); });
            try {
                assertTrue(secondStarted.await(10, TimeUnit.SECONDS));
                // PostgreSQL confirms a real waiting lock, not just a scheduled worker.
                long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (!Boolean.TRUE.equals(jdbc.queryForObject(sql.load("sql/booking/has_waiting_declaration_for_test.sql"), Map.of(), Boolean.class))) {
                    assertTrue(System.nanoTime() < until, "Expected the second transaction to wait in PostgreSQL");
                    Thread.sleep(10);
                }
            } finally { release.countDown(); }
            first.get(20, TimeUnit.SECONDS);
            Object loser = second.get(20, TimeUnit.SECONDS);
            if (declarationFirst) assertEquals(false, loser);
            else assertEquals(ErrorCode.BOOKING_INVALID_STATUS_TRANSITION, assertInstanceOf(DomainException.class, loser).errorCode());
        } finally { release.countDown(); }
        assertState(b, declarationFirst ? DECLARED : null, declarationFirst ? "PENDING_PAYMENT" : "CANCELLED", declarationFirst ? "HELD" : "RELEASED");
    }
    @ParameterizedTest @ValueSource(strings = {"clear", "move", "expiry", "initial", "expired", "cancelled"})
    void databaseRejectsDeclarationTampering(String attack) {
        var b = fixture(); when(clock.instant()).thenReturn(DECLARED);
        if (attack.equals("cancelled")) { try (var scope = customer(b)) { cancellations.cancel(new CancelBookingCommand(b.code())); } }
        else if (!attack.equals("expired")) declare(b);
        var failure = assertThrows(SensitiveSqlFailure.class, () -> new TransactionTemplate(transactions).executeWithoutResult(tx ->
                SensitiveSql.execute(() -> jdbc.update(sql.load("sql/booking/attack_declaration_for_test.sql"), Map.of("code", b.code(), "attack", attack)))));
        assertEquals("23514", failure.sqlState());
        assertEquals(attack.equals("initial") ? "chk_booking_snapshot_immutable" : attack.equals("expired")
                ? "chk_booking_deposit_declaration" : "chk_booking_deposit_declaration_once", failure.constraint());
    }
    private Booking fixture() {
        long id = SEQUENCE.incrementAndGet(); String suffix = String.format(Locale.ROOT, "DD%04d", id);
        return new TransactionTemplate(transactions).execute(tx -> {
            var hold = availability.hold(9_500_000_000L + id, new Period(START, END), terms().turnaroundBuffer(), "DT-2611-" + suffix);
            var template = booking();
            var value = Booking.create("DT-2611-" + suffix, "TK-" + suffix, "BG-2611-" + suffix, "XE-" + suffix,
                    "CN-TEST01", hold.code(), START, END, template.rentalType(), template.driveMode(), template.pickupMethod(),
                    price(), terms(), hold.holdExpiresAt(), CREATED, paymentTerms());
            assertTrue(writes.insert(value)); return value;
        });
    }
    private BookingDetail declare(Booking b) { try (var scope = customer(b)) { return declarations.declare(new DeclareDepositCommand(b.code())); } }
    private ServiceCallerTestScope customer(Booking b) { return ServiceCallerTestScope.open(new CallerRef(b.customerAccountCode(), Set.of("CUSTOMER"), null)); }
    private Booking stored(Booking b) { return reads.loadOwned(b.code(), b.customerAccountCode()).orElseThrow(); }
    private ExpireBookingHoldCommand expiry(Booking b, Instant at) { return new ExpireBookingHoldCommand(b.code(), b.reservationCode(), at); }
    private void assertState(Booking b, Instant at, String bookingStatus, String reservationStatus) {
        var state = jdbc.queryForMap(sql.load("sql/booking/read_declaration_state_for_test.sql"), Map.of("code", b.code()));
        var expected = at == null ? b.initialHoldExpiresAt() : at.plus(Duration.ofHours(12));
        assertEquals(expected, instant(state.get("booking_expiry"))); assertEquals(expected, instant(state.get("reservation_expiry")));
        assertEquals(b.initialHoldExpiresAt(), instant(state.get("initial_hold_expires_at")));
        assertEquals(at, instant(state.get("deposit_declared_at"))); assertEquals(at, instant(state.get("hold_extended_at")));
        assertEquals(bookingStatus, state.get("booking_status")); assertEquals(reservationStatus, state.get("reservation_status"));
        assertEquals(0L, state.get("receipts"));
    }
    private static Instant instant(Object value) { return value == null ? null : ((java.sql.Timestamp) value).toInstant(); }
    private static Object outcome(Callable<?> action) { try { return action.call(); } catch (Exception failure) { return failure; } }
    private static void assertCode(ErrorCode code, Runnable action) { assertEquals(code, assertThrows(DomainException.class, action::run).errorCode()); }
    private static void await(CountDownLatch latch) { try { assertTrue(latch.await(15, TimeUnit.SECONDS)); } catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); } }
}
