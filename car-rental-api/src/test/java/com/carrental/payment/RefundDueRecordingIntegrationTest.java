package com.carrental.payment;

import com.carrental.PostgresTestConfiguration;
import com.carrental.identity.adapter.in.internal.ServiceCallerTestScope;
import com.carrental.identity.api.CallerRef;
import com.carrental.payment.api.*;
import com.carrental.payment.application.port.out.*;
import com.carrental.payment.domain.*;
import com.carrental.pricing.api.HolidayCalendarDirectory;
import com.carrental.pricing.api.HolidayCalendarRef;
import com.carrental.shared.sql.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Receipt, refund, audit và PostgreSQL thật; booking cung cấp trạng thái/cọc đã khoá qua cổng nội bộ. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RefundDueRecordingIntegrationTest {
    private static final Instant AT = Instant.parse("2026-11-28T03:00:00.123456Z");
    private static final BigDecimal DEPOSIT = new BigDecimal("100");
    private static final CallerRef ACCOUNTANT = new CallerRef("TK-ACTOR1", Set.of("ACCOUNTANT"), null);
    @Autowired ReceiptDirectory receipts;
    @Autowired RefundDueDirectory refunds;
    @Autowired ReadRefundDuePort reads;
    @Autowired ReadBookingLedgerPort balances;
    @Autowired WriteBookingLedgerPort locks;
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sql;
    @Autowired PlatformTransactionManager transactions;
    @MockitoSpyBean Clock clock;
    @MockitoSpyBean HolidayCalendarDirectory calendars;
    @MockitoSpyBean WriteRefundDuePort writes;
    @MockitoSpyBean GenerateLedgerCodePort codes;

    @BeforeEach void fixtures() {
        doReturn(AT).when(clock).instant();
        doReturn(new HolidayCalendarRef(LocalDate.of(2027, 12, 31), Set.of(LocalDate.of(2026, 11, 30))))
                .when(calendars).at(any());
    }
    @AfterEach void restore() { reset(clock, calendars, writes, codes); }

    @Test void shortThenExactDepositRequiresNoRefund() {
        var context = context();
        var first = recordAndAllocate(context, "30", false);
        assertFalse(first.coversDeposit()); assertTrue(first.refund().isEmpty());
        var second = recordAndAllocate(context, "70", false);
        assertTrue(second.coversDeposit()); assertEquals(DEPOSIT, second.totalReceived()); assertTrue(second.refund().isEmpty());
        assertLedger(context, "100", "0", 0, 2);
        verifyNoInteractions(calendars);
    }

    @Test void onlyNewExcessIsRefundedAcrossSeveralReceipts() {
        var context = context();
        recordAndAllocate(context, "30", false);
        var second = recordAndAllocate(context, "90", false);
        assertTrue(second.coversDeposit()); assertEquals(money("20"), second.refund().orElseThrow().amount());
        assertEquals("EXCESS_RECEIPT", second.refund().orElseThrow().reason());
        var third = recordAndAllocate(context, "50", false);
        assertTrue(third.coversDeposit()); assertEquals(money("50"), third.refund().orElseThrow().amount());
        assertLedger(context, "170", "70", 2, 3);
    }

    @Test void refundDeadlineIsFrozenAtReceiptEventAndDoesNotNeedCustomerBank() {
        var context = context(); var result = recordAndAllocate(context, "120", false);
        var due = result.refund().orElseThrow();
        assertEquals(AT, due.createdAt());
        assertEquals(Instant.parse("2026-12-03T16:59:59.999999Z"), due.dueAt());
        assertFalse(due.calendarIncomplete());
        doReturn(AT.plusSeconds(86400)).when(clock).instant();
        doThrow(new IllegalStateException("Calendar must not be read for replay.")).when(calendars).at(any());
        var replay = tx(() -> refunds.allocateReceipt(due.sourceReceiptCode(), DEPOSIT, false));
        assertEquals(due, replay.refund().orElseThrow());
        assertLedger(context, "120", "20", 1, 1);
    }

    @Test void undeclaredCalendarDoesNotBlockRefundAndPersistsFlag() {
        doReturn(new HolidayCalendarRef(LocalDate.of(2026, 11, 28), Set.of())).when(calendars).at(any());
        var context = context(); var due = recordAndAllocate(context, "120", false).refund().orElseThrow();
        assertTrue(due.calendarIncomplete());
        assertEquals(Instant.parse("2026-12-02T16:59:59.999999Z"), due.dueAt());
        assertEquals(due.dueAt(), reads.findByCode(due.code()).orElseThrow().deadline().dueAt());
        assertTrue(reads.findByCode(due.code()).orElseThrow().deadline().calendarIncomplete());
    }

    @ParameterizedTest @ValueSource(strings = {"CUSTOMER_CANCELLATION", "HOLD_EXPIRY"})
    void cancellationRefundsAllPartialReceiptsWithoutHttpCaller(String reason) {
        var context = context(); recordAndAllocate(context, "30", false); recordAndAllocate(context, "40", false);
        var eventAt = AT.plusSeconds(86400 * 3);
        var due = cancel(context, reason, eventAt).orElseThrow();
        assertEquals(money("70"), due.amount()); assertEquals(reason, due.reason()); assertNull(due.sourceReceiptCode());
        assertEquals(eventAt, due.createdAt());
        assertEquals(Instant.parse("2026-12-04T16:59:59.999999Z"), due.dueAt());
        assertLedger(context, "70", "70", 1, 2);
    }

    @Test void cancellationWithNoMoneyProducesNoZeroRefund() {
        var context = context();
        assertTrue(cancel(context, "HOLD_EXPIRY", AT).isEmpty());
        assertLedger(context, "0", "0", 0, 0); verifyNoInteractions(calendars);
    }

    @Test void receiptAfterCancellationIsEntirelyRefundedWithoutRestoringDeposit() {
        var context = context(); recordAndAllocate(context, "30", false);
        var initial = cancel(context, "HOLD_EXPIRY", AT).orElseThrow();
        var later = recordAndAllocate(context, "200", true);
        assertFalse(later.coversDeposit()); assertEquals(money("200"), later.refund().orElseThrow().amount());
        assertEquals("CANCELLED_BOOKING_RECEIPT", later.refund().orElseThrow().reason());
        var retry = cancel(context, "CUSTOMER_CANCELLATION", AT.plusSeconds(86400)).orElseThrow();
        assertEquals(initial, retry);
        assertLedger(context, "230", "230", 2, 2);
    }

    @Test void replayOfReceiptRefundPreservesDeadlineAndIdentity() {
        var context = context(); var original = recordAndAllocate(context, "150", true).refund().orElseThrow();
        var replay = tx(() -> refunds.allocateReceipt(original.sourceReceiptCode(), DEPOSIT, true));
        assertEquals(original, replay.refund().orElseThrow()); assertFalse(replay.coversDeposit());
        assertLedger(context, "150", "150", 1, 1);
    }

    @Test void cancellationReplayNeverRecalculatesHolidayDeadline() {
        var context = context(); recordAndAllocate(context, "30", false);
        var original = cancel(context, "HOLD_EXPIRY", AT).orElseThrow();
        doThrow(new IllegalStateException("Calendar must not be read twice.")).when(calendars).at(any());
        assertEquals(original, cancel(context, "CUSTOMER_CANCELLATION", AT.plusSeconds(86400)).orElseThrow());
    }

    @Test void alreadyRefundableCancelledReceiptsDoNotProduceAnotherAggregateRefund() {
        var context = context(); recordAndAllocate(context, "120", true); recordAndAllocate(context, "50", true);
        assertTrue(cancel(context, "HOLD_EXPIRY", AT).isEmpty());
        assertLedger(context, "170", "170", 2, 2);
    }

    @Test void cancellationRefundRollsBackWithCaller() {
        var context = context(); recordAndAllocate(context, "30", false);
        final String[] code = {null};
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            code[0] = refunds.refundCancellation(context.bookingCode(), context.customerAccountCode(), context.branchCode(), "HOLD_EXPIRY", AT)
                    .orElseThrow().code();
            status.setRollbackOnly();
        });
        assertLedger(context, "30", "0", 0, 1); assertEquals(0, countCode(code[0]));
    }

    @Test void failureAfterRefundInsertRollsBackReceiptAuditKeyAndBothCodes() {
        var context = context(); var input = input(context, "120");
        WriteRefundDuePort target = AopTestUtils.getUltimateTargetObject(writes);
        doAnswer(call -> { call.callRealMethod(); throw new IllegalStateException("Injected after refund insert."); }).when(target).insert(any());
        try {
            assertThrows(IllegalStateException.class, () -> recordAndAllocate(input, false));
        } finally { reset(target); }
        assertLedger(context, "0", "0", 0, 0);
        assertEquals(0L, countKey(input.idempotencyKey()));
        assertEquals(money("20"), recordAndAllocate(input, false).refund().orElseThrow().amount());
    }

    @Test void outerRollbackRemovesAutomaticallyCreatedRefund() {
        var context = context(); final String[] receipt = {null}; final String[] due = {null};
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            var result = recordAndAllocate(input(context, "120"), false);
            due[0] = result.refund().orElseThrow().code(); receipt[0] = result.refund().orElseThrow().sourceReceiptCode();
            status.setRollbackOnly();
        });
        assertLedger(context, "0", "0", 0, 0);
        for (String code : List.of(receipt[0], due[0])) assertEquals(0, countCode(code));
    }

    @Test void refusesMissingTransactionForBothPaths() {
        var context = context();
        assertThrows(IllegalTransactionStateException.class, () -> refunds.allocateReceipt("TT-2611-RECEIPT1", DEPOSIT, false));
        assertThrows(IllegalTransactionStateException.class, () -> refunds.refundCancellation(context.bookingCode(), context.customerAccountCode(),
                context.branchCode(), "HOLD_EXPIRY", AT));
    }

    @Test void wrongOwnerOrBranchIsNotSilentlyIgnoredInTotals() {
        var context = context(); recordAndAllocate(context, "30", false);
        for (var wrong : List.of(new BookingLedgerContext(context.bookingCode(), "TK-OTHER1", context.branchCode()),
                new BookingLedgerContext(context.bookingCode(), context.customerAccountCode(), "CN-OTHER1"))) {
            assertThrows(SensitiveSqlFailure.class, () -> cancel(wrong, "HOLD_EXPIRY", AT));
        }
        assertLedger(context, "30", "0", 0, 1);
    }

    @Test void sourceReceiptCannotBeAttachedToAnotherBookingOrWithWrongAmount() {
        var context = context(); var input = input(context, "120");
        var receipt = recordOnly(input);
        for (var wrong : List.of(new RefundDue("TT-2611-FKSCOPE1", context(), money("20"), RefundDueReason.EXCESS_RECEIPT,
                        receipt.receipt().code(), money("120"), AT, deadline()),
                new RefundDue("TT-2611-FKAMOUNT", context, money("20"), RefundDueReason.EXCESS_RECEIPT,
                        receipt.receipt().code(), money("121"), AT, deadline()))) {
            var failure = assertThrows(SensitiveSqlFailure.class, () -> tx(() -> {
                assertTrue(writes.tryInsertCode(wrong.code())); writes.insert(wrong); return null;
            }));
            assertEquals("23503", failure.sqlState()); assertEquals("fk_payment_refund_due_receipt", failure.constraint());
        }
        assertLedger(context, "120", "0", 0, 1);
    }

    @Test void retriesCodeCollisionAndExhaustionDoesNotLoseMoney() {
        var context = context(); var receipt = recordOnly(input(context, "120"));
        doReturn(receipt.receipt().code(), "TT-2611-RFCODE01").when(codes).next(any());
        var due = tx(() -> refunds.allocateReceipt(receipt.receipt().code(), DEPOSIT, false)).refund().orElseThrow();
        assertEquals("TT-2611-RFCODE01", due.code());
        reset(codes);
        var other = context(); var otherReceipt = recordOnly(input(other, "120"));
        doReturn(receipt.receipt().code()).when(codes).next(any());
        assertThrows(IllegalStateException.class, () -> tx(() -> refunds.allocateReceipt(otherReceipt.receipt().code(), DEPOSIT, false)));
        assertLedger(other, "120", "0", 0, 1);
    }

    @Test void twoRealTransactionsAllocateDifferentReceiptsWithoutLosingExcess() throws Exception {
        // Phép thử đảo: thay SELECT pg_advisory_xact_lock(...) trong file SQL production bằng SELECT 1;
        // chạy riêng method rồi khôi phục. Không thay constraint lịch xe hoặc sổ tiền.
        var context = context(); var firstInput = input(context, "60"); var secondInput = input(context, "60");
        var firstRecorded = new CountDownLatch(1); var releaseFirst = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1); var secondAllocated = new CountDownLatch(1); var releaseSecond = new CountDownLatch(1);
        var firstPid = new AtomicInteger(); var secondPid = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> tx(() -> {
                firstPid.set(pid()); var recorded = recordOnly(firstInput); firstRecorded.countDown(); await(releaseFirst);
                return refunds.allocateReceipt(recorded.receipt().code(), DEPOSIT, false);
            }));
            await(firstRecorded);
            var second = pool.submit(() -> tx(() -> {
                secondPid.set(pid()); secondStarted.countDown(); var recorded = recordOnly(secondInput);
                var result = refunds.allocateReceipt(recorded.receipt().code(), DEPOSIT, false);
                secondAllocated.countDown(); await(releaseSecond); return result;
            }));
            try {
                await(secondStarted);
                // Bản đúng: B chờ khoá. Bản đảo: B đã phân bổ nhưng chưa commit, A không thấy khoản của B.
                var limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (secondAllocated.getCount() != 0 && !waitingOnLock(secondPid.get()) && System.nanoTime() < limit) {
                    Thread.sleep(10);
                }
                assertTrue(secondAllocated.getCount() == 0 || waitingOnLock(secondPid.get()));
                releaseFirst.countDown(); var a = first.get(20, TimeUnit.SECONDS);
                releaseSecond.countDown(); var b = second.get(20, TimeUnit.SECONDS);
                assertNotEquals(firstPid.get(), secondPid.get());
                assertEquals(1, List.of(a, b).stream().filter(ReceiptAllocationRef::coversDeposit).count());
                assertLedger(context, "120", "20", 1, 2);
            } finally { releaseFirst.countDown(); releaseSecond.countDown(); }
        }
    }

    @Test void concurrentCancellationCausesReturnOneFrozenRefund() throws Exception {
        var context = context(); recordAndAllocate(context, "70", false);
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> cancellationRace(context, "HOLD_EXPIRY", ready, start));
            var b = pool.submit(() -> cancellationRace(context, "CUSTOMER_CANCELLATION", ready, start));
            try { await(ready); } finally { start.countDown(); }
            var first = a.get(20, TimeUnit.SECONDS); var second = b.get(20, TimeUnit.SECONDS);
            assertNotEquals(first.pid, second.pid); assertEquals(first.refund, second.refund);
        }
        assertLedger(context, "70", "70", 1, 1);
    }

    @Test void concurrentSameReceiptRefundIsCreatedOnce() throws Exception {
        var context = context(); var receipt = recordOnly(input(context, "120"));
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<RefundOutcome> action = () -> tx(() -> {
                int pid = pid(); ready.countDown(); await(start);
                return new RefundOutcome(pid, refunds.allocateReceipt(receipt.receipt().code(), DEPOSIT, false).refund().orElseThrow());
            });
            var a = pool.submit(action); var b = pool.submit(action);
            try { await(ready); } finally { start.countDown(); }
            var first = a.get(20, TimeUnit.SECONDS); var second = b.get(20, TimeUnit.SECONDS);
            assertNotEquals(first.pid, second.pid); assertEquals(first.refund, second.refund);
        }
        assertLedger(context, "120", "20", 1, 1);
    }

    private RefundOutcome cancellationRace(BookingLedgerContext context, String reason, CountDownLatch ready, CountDownLatch start) {
        return tx(() -> { int pid = pid(); ready.countDown(); await(start); return new RefundOutcome(pid, cancel(context, reason, AT).orElseThrow()); });
    }
    private ReceiptAllocationRef recordAndAllocate(BookingLedgerContext context, String amount, boolean cancelled) {
        return recordAndAllocate(input(context, amount), cancelled);
    }
    private ReceiptAllocationRef recordAndAllocate(ReceiptRecording input, boolean cancelled) {
        return tx(() -> {
            var result = recordOnly(input); assertTrue(result.newlyRecorded());
            return refunds.allocateReceipt(result.receipt().code(), DEPOSIT, cancelled);
        });
    }
    private ReceiptRecordingRef recordOnly(ReceiptRecording input) {
        try (var caller = ServiceCallerTestScope.open(ACCOUNTANT)) { return tx(() -> receipts.record(input)); }
    }
    private Optional<RefundDueRef> cancel(BookingLedgerContext context, String reason, Instant at) {
        return tx(() -> refunds.refundCancellation(context.bookingCode(), context.customerAccountCode(), context.branchCode(), reason, at));
    }
    private BookingLedgerContext context() {
        return new BookingLedgerContext("DT-2611-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT),
                "TK-OWNER1", "CN-BRANCH");
    }
    private ReceiptRecording input(BookingLedgerContext context, String amount) {
        return new ReceiptRecording(context.bookingCode(), context.customerAccountCode(), context.branchCode(), "LOCAL", "TEST-000000",
                money(amount), UUID.randomUUID().toString(), null, UUID.randomUUID().toString(), UUID.randomUUID().toString());
    }
    private RefundDeadline deadline() { return new RefundDeadline(Instant.parse("2026-12-03T16:59:59.999999Z"), false); }
    private static BigDecimal money(String amount) { return new BigDecimal(amount); }
    private void assertLedger(BookingLedgerContext context, String received, String due, int dueCount, int auditCount) {
        var balance = tx(() -> { locks.lock(context.bookingCode()); return balances.balance(context); });
        assertEquals(money(received), balance.received()); assertEquals(money(due), balance.refundDue());
        var counts = jdbc.queryForMap(sql.load("sql/payment/count_refund_recording_for_test.sql"), Map.of("booking", context.bookingCode()));
        assertEquals((long) dueCount, counts.get("refunds")); assertEquals((long) auditCount, counts.get("audits"));
    }
    private long countKey(String key) {
        return SensitiveSql.execute(() -> jdbc.queryForObject(sql.load("sql/payment/count_receipt_key_for_test.sql"),
                Map.of("keyHash", ReceiptInput.digest(key), "booking", "DT-2611-NONE00"), Long.class));
    }
    private int countCode(String code) {
        return jdbc.queryForObject(sql.load("sql/audit/count_ledger_code_for_test.sql"), Map.of("code", code), Integer.class);
    }
    private int pid() { return jdbc.getJdbcTemplate().queryForObject("SELECT pg_backend_pid()", Integer.class); }
    private boolean waitingOnLock(int pid) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE pid = :pid AND wait_event_type = 'Lock')",
                Map.of("pid", pid), Boolean.class));
    }
    private <T> T tx(Supplier<T> action) {
        var transaction = new TransactionTemplate(transactions); transaction.setTimeout(25);
        return transaction.execute(status -> action.get());
    }
    private static void await(CountDownLatch latch) {
        try { assertTrue(latch.await(15, TimeUnit.SECONDS)); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); }
    }
    private record RefundOutcome(int pid, RefundDueRef refund) {}
}
