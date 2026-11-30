package com.carrental.payment;

import com.carrental.PostgresTestConfiguration;
import com.carrental.audit.application.port.out.WriteAuditEventPort;
import com.carrental.branch.api.BranchDirectory;
import com.carrental.branch.application.command.CreateBranchCommand;
import com.carrental.branch.application.port.in.CreateBranchUseCase;
import com.carrental.identity.adapter.in.internal.ServiceCallerTestScope;
import com.carrental.identity.api.CallerRef;
import com.carrental.payment.api.*;
import com.carrental.payment.application.port.out.GenerateLedgerCodePort;
import com.carrental.payment.domain.ReceiptInput;
import com.carrental.shared.error.*;
import com.carrental.shared.sql.*;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Cổng payment thật -> use case -> SQL -> PostgreSQL + audit thật, trong transaction của bên gọi. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReceiptRecordingIntegrationTest {
    private static final Instant AT = Instant.parse("2026-11-26T03:00:00.123456Z");
    private static final CallerRef ACCOUNTANT = new CallerRef("TK-ACTOR1", Set.of("ACCOUNTANT"), null);
    private static final CallerRef ADMIN = new CallerRef("TK-ACTOR2", Set.of("ADMIN"), null);
    @Autowired ReceiptDirectory receipts;
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sql;
    @Autowired PlatformTransactionManager transactions;
    @Autowired CreateBranchUseCase createBranch;
    @Autowired BranchDirectory branches;
    @Autowired Environment environment;
    @MockitoSpyBean Clock clock;
    @MockitoSpyBean WriteAuditEventPort audit;
    @MockitoSpyBean GenerateLedgerCodePort codes;
    @BeforeEach void fixedTime() { doReturn(AT).when(clock).instant(); }
    @AfterEach void restoreSpies() { reset(clock, audit, codes); }

    @Test void recordsActualAmountAndReplaysOriginalReceiptWithExactlyOneAudit() {
        var input = input();
        var first = record(ACCOUNTANT, input);
        doReturn(AT.plusSeconds(100)).when(clock).instant();
        var replay = record(ACCOUNTANT, copy(input, input.amount(), input.bankTransactionReference(), input.idempotencyKey(), null, "another-request"));
        assertTrue(first.newlyRecorded()); assertFalse(replay.newlyRecorded());
        assertEquals(first.receipt(), replay.receipt()); assertEquals(AT, first.receipt().recordedAt());
        assertEquals(input.amount(), first.receipt().amount());
        assertTrue(first.receipt().code().matches("TT-2611-[A-Z0-9]{8}"));
        assertCounts(input, 1, 1, 1);
    }

    @ParameterizedTest @ValueSource(strings = {"amount", "reference", "booking", "bank", "account", "customer", "branch", "reason"})
    void rejectsSameKeyWithDifferentContent(String field) {
        var input = input();
        // Manager được nhập lý do hợp lệ để kiểm fingerprint, không vướng validation của accountant.
        var managerInput = managerInput(input, "Local reason");
        var manager = manager(managerInput.branchCode());
        record(manager, managerInput);
        var changed = new ReceiptRecording(field.equals("booking") ? "DT-2611-OTHER1" : managerInput.bookingCode(),
                field.equals("customer") ? "TK-OTHER1" : managerInput.customerAccountCode(),
                field.equals("branch") ? "CN-OTHER1" : managerInput.branchCode(),
                field.equals("bank") ? "OTHER-BANK" : managerInput.companyBankCode(),
                field.equals("account") ? "OTHER-ACCOUNT" : managerInput.companyAccountNumber(),
                field.equals("amount") ? new BigDecimal("2") : managerInput.amount(),
                field.equals("reference") ? "OTHER-REFERENCE" : managerInput.bankTransactionReference(),
                field.equals("reason") ? "Changed reason" : managerInput.overrideReason(), managerInput.idempotencyKey(), "request-2");
        // Quyền đi trước replay: đổi chi nhánh bị 403, không rò dữ liệu key của chi nhánh cũ.
        assertError(field.equals("branch") ? ErrorCode.ACCESS_DENIED : ErrorCode.IDEMPOTENCY_KEY_REUSED,
                () -> record(manager, changed));
        assertCounts(managerInput, 1, 1, 1);
    }

    @Test void exact24HourBoundaryReusesKeyButBankReferenceRemainsUnique() {
        var input = input(); var first = record(ACCOUNTANT, input);
        doReturn(AT.plusSeconds(86400).minusNanos(1000)).when(clock).instant();
        assertFalse(record(ACCOUNTANT, input).newlyRecorded());
        doReturn(AT.plusSeconds(86400)).when(clock).instant();
        assertError(ErrorCode.PAYMENT_TRANSACTION_ALREADY_RECORDED, () -> record(ACCOUNTANT, input));
        var next = copy(input, input.amount(), "new-" + UUID.randomUUID(), input.idempotencyKey(), null, "request-3");
        var result = record(ACCOUNTANT, next);
        assertTrue(result.newlyRecorded()); assertNotEquals(first.receipt().code(), result.receipt().code());
        assertCounts(input, 2, 2, 1);
    }

    @Test void sameKeyBelongsToCallerAndDifferentBankAccountCanReuseReference() {
        var input = input(); record(ACCOUNTANT, input);
        var changed = new ReceiptRecording(input.bookingCode(), input.customerAccountCode(), input.branchCode(), input.companyBankCode(),
                "OTHER-ACCOUNT", input.amount(), input.bankTransactionReference(), null, input.idempotencyKey(), "request-2");
        assertTrue(record(ADMIN, changed).newlyRecorded());
        assertCounts(input, 2, 2, 2);
    }

    @ParameterizedTest @ValueSource(strings = {"CUSTOMER", "BRANCH_STAFF", "DOCUMENT_VERIFIER", "HOST"})
    void rejectsUnauthorizedRoleWithoutWriting(String role) {
        var input = input();
        assertError(ErrorCode.ACCESS_DENIED, () -> record(new CallerRef("TK-ACTOR3", Set.of(role), null), input));
        assertCounts(input, 0, 0, 0);
    }

    @Test void managerRequiresOwnBranchAndReasonAndAuditDerivesActingRole() {
        var input = managerInput(input(), "Local substitution reason"); var manager = manager(input.branchCode());
        var noReason = copy(input, input.amount(), input.bankTransactionReference(), input.idempotencyKey(), null, "request-1");
        assertError(ErrorCode.PAYMENT_OVERRIDE_REASON_REQUIRED, () -> record(manager, noReason));
        assertError(ErrorCode.ACCESS_DENIED, () -> record(new CallerRef("TK-ACTOR3", Set.of("BRANCH_MANAGER"), null), input));
        var other = managerInput(input(), "Other branch");
        assertError(ErrorCode.ACCESS_DENIED, () -> record(manager(other.branchCode()), input));
        var result = record(manager, input);
        var events = SensitiveSql.execute(() -> jdbc.queryForList(sql.load("sql/audit/read_payment_event_for_test.sql"), Map.of("code", result.receipt().code())));
        assertEquals(1, events.size());
        assertEquals("ACCOUNTANT", events.getFirst().get("acting_for_role"));
        assertEquals("PAYMENT_RECEIPT_RECORDED_ON_BEHALF", events.getFirst().get("action"));
        assertEquals(input.overrideReason(), events.getFirst().get("override_reason"));
        assertCounts(input, 1, 1, 1);
    }

    @Test void accountantCannotSupplyOverrideReasonAndRevokedRoleCannotReplay() {
        var input = input();
        assertError(ErrorCode.INVALID_REQUEST, () -> record(ACCOUNTANT,
                copy(input, input.amount(), input.bankTransactionReference(), input.idempotencyKey(), "reason", "request")));
        record(ACCOUNTANT, input);
        assertError(ErrorCode.ACCESS_DENIED, () -> record(new CallerRef(ACCOUNTANT.accountCode(), Set.of("CUSTOMER"), null), input));
        assertCounts(input, 1, 1, 1);
    }

    @Test void requiresOuterTransactionAndHttpCaller() {
        var input = input();
        try (var caller = ServiceCallerTestScope.open(ACCOUNTANT)) {
            assertThrows(IllegalTransactionStateException.class, () -> receipts.record(input));
        }
        assertThrows(IllegalStateException.class, () -> tx(() -> receipts.record(input)));
        assertCounts(input, 0, 0, 0);
    }

    @Test void callerRollbackRemovesKeyReceiptAuditAndReservedCode() {
        var input = input(); final String[] code = {null};
        try (var caller = ServiceCallerTestScope.open(ACCOUNTANT)) {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                code[0] = receipts.record(input).receipt().code(); status.setRollbackOnly();
            });
        }
        assertCounts(input, 0, 0, 0); assertCodeCount(code[0], 0);
        assertTrue(record(ACCOUNTANT, input).newlyRecorded());
    }

    @Test void failureAfterRealAuditInsertRollsBackAllAndRetrySucceeds() {
        var input = input();
        doAnswer(call -> { call.callRealMethod(); throw new IllegalStateException("Injected after audit insert."); }).when(audit).insertPaymentReceipt(any());
        try { assertThrows(IllegalStateException.class, () -> record(ACCOUNTANT, input)); }
        finally { reset(audit); }
        assertCounts(input, 0, 0, 0);
        assertTrue(record(ACCOUNTANT, input).newlyRecorded());
        assertCounts(input, 1, 1, 1);
    }

    @Test void retriesPublicCodeCollisionWithoutLeavingAbortedTransaction() {
        var first = record(ACCOUNTANT, input()); var input = input();
        doReturn(first.receipt().code(), "TT-2611-COLLIDE1").when(codes).next(any());
        var result = record(ACCOUNTANT, input);
        assertEquals("TT-2611-COLLIDE1", result.receipt().code());
        assertFalse(record(ACCOUNTANT, input).newlyRecorded());
        assertCounts(input, 1, 1, 1);
    }

    @Test void unrelatedUniqueFailureIsNotMisreportedAsDuplicateBankTransaction() {
        var input = input();
        doAnswer(call -> { call.callRealMethod(); return call.callRealMethod(); }).when(audit).insertPaymentReceipt(any());
        var failure = assertThrows(SensitiveSqlFailure.class, () -> record(ACCOUNTANT, input));
        assertEquals("23505", failure.sqlState()); assertEquals("uq_audit_payment_receipt", failure.constraint());
        assertCounts(input, 0, 0, 0);
    }

    @Test void databaseRejectsWrongRetentionAndClaimWithoutCommittedResult() {
        var input = input();
        for (String ttl : List.of("23 hours", "25 hours", "30 days")) {
            var failure = assertThrows(SensitiveSqlFailure.class, () -> SensitiveSql.execute(() -> tx(() ->
                    jdbc.update(sql.load("sql/payment/insert_receipt_claim_for_test.sql"), Map.of(
                            "hash", ReceiptInput.digest(input.idempotencyKey()), "ttl", ttl)))));
            assertEquals("23514", failure.sqlState()); assertEquals("chk_payment_receipt_idempotency_time", failure.constraint());
        }
        var orphan = assertThrows(SensitiveSqlFailure.class, () -> SensitiveSql.execute(() -> tx(() ->
                jdbc.update(sql.load("sql/payment/insert_receipt_claim_for_test.sql"), Map.of(
                        "hash", ReceiptInput.digest(input.idempotencyKey()), "ttl", "24 hours")))));
        assertEquals("23503", orphan.sqlState()); assertEquals("fk_payment_receipt_idempotency_code", orphan.constraint());
        assertCounts(input, 0, 0, 0);
    }

    @Test void exhaustedCodeCollisionsRollbackClaimAndPreserveOriginalReceipt() {
        var original = record(ACCOUNTANT, input()); var input = input();
        doReturn(original.receipt().code()).when(codes).next(any());
        assertThrows(IllegalStateException.class, () -> record(ACCOUNTANT, input));
        assertCounts(input, 0, 0, 0); assertCodeCount(original.receipt().code(), 1);
    }

    @Test void concurrentSameKeyRecordsOnceAndBothReceiveSameReceipt() throws Exception {
        var input = input(); var outcomes = race(ACCOUNTANT, input, ACCOUNTANT, input);
        assertTrue(outcomes.stream().allMatch(o -> o.failure == null));
        assertEquals(outcomes.getFirst().result.receipt(), outcomes.getLast().result.receipt());
        assertEquals(1, outcomes.stream().filter(o -> o.result.newlyRecorded()).count());
        assertCounts(input, 1, 1, 1);
    }

    @Test void concurrentSameKeyDifferentAmountRejectsOne() throws Exception {
        var input = input();
        var changed = copy(input, new BigDecimal("2"), input.bankTransactionReference(), input.idempotencyKey(), null, "request-2");
        var outcomes = race(ACCOUNTANT, input, ACCOUNTANT, changed);
        assertOneWinner(outcomes, ErrorCode.IDEMPOTENCY_KEY_REUSED);
        assertCounts(input, 1, 1, 1);
    }

    @Test void concurrentActorsWithDifferentKeysCannotRecordSameBankTransaction() throws Exception {
        // Phép thử đảo chỉ trên Testcontainers, bỏ comment rồi chạy riêng method và khôi phục:
        // jdbc.getJdbcTemplate().execute("ALTER TABLE payment.receipt DROP CONSTRAINT uq_payment_receipt_bank_transaction");
        var input = input();
        var second = copy(input, input.amount(), input.bankTransactionReference(), UUID.randomUUID().toString(), null, "request-2");
        assertOneWinner(race(ACCOUNTANT, input, ADMIN, second), ErrorCode.PAYMENT_TRANSACTION_ALREADY_RECORDED);
        assertCounts(input, 1, 1, 1);
    }

    @Test void concurrentDifferentTransactionsBothCommit() throws Exception {
        var input = input();
        var second = copy(input, input.amount(), UUID.randomUUID().toString(), UUID.randomUUID().toString(), null, "request-2");
        var outcomes = race(ACCOUNTANT, input, ADMIN, second);
        assertTrue(outcomes.stream().allMatch(o -> o.failure == null && o.result.newlyRecorded()));
        assertCounts(input, 2, 2, 2);
    }

    @Test void sensitiveBankReferenceAndReasonDoNotLeakThroughSqlOrExceptions() {
        var original = managerInput(input(), "PRIVATE-REASON-" + UUID.randomUUID());
        var manager = manager(original.branchCode());
        var root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        var binds = (Logger) LoggerFactory.getLogger("org.springframework.jdbc.core.StatementCreatorUtils");
        var previous = binds.getLevel();
        var logs = new ListAppender<ILoggingEvent>(); logs.setContext(root.getLoggerContext()); logs.start(); root.addAppender(logs);
        binds.setLevel(Level.TRACE);
        try {
            record(manager, original);
            var duplicate = copy(original, original.amount(), original.bankTransactionReference(), UUID.randomUUID().toString(), original.overrideReason(), "request-2");
            var failure = assertThrows(DomainException.class, () -> record(manager, duplicate));
            assertEquals(ErrorCode.PAYMENT_TRANSACTION_ALREADY_RECORDED, failure.errorCode()); assertNull(failure.getCause());
            String captured = logs.list.stream().map(item -> item.getFormattedMessage()
                    + (item.getThrowableProxy() == null ? "" : ThrowableProxyUtil.asString(item.getThrowableProxy())))
                    .collect(java.util.stream.Collectors.joining("\n"));
            for (String value : List.of(original.companyAccountNumber(), original.bankTransactionReference(), original.overrideReason(), original.idempotencyKey())) {
                assertFalse(captured.contains(value)); assertFalse(failure.toString().contains(value));
            }
            var p6 = logs.list.stream().filter(item -> item.getLoggerName().equals("p6spy")).toList();
            if (environment.acceptsProfiles(Profiles.of("sql-log"))) {
                assertFalse(p6.isEmpty()); assertTrue(p6.stream().anyMatch(item -> item.getFormattedMessage().contains("[REDACTED sensitive SQL]")));
            } else assertTrue(p6.isEmpty());
        } finally { binds.setLevel(previous); root.detachAppender(logs); logs.stop(); }
    }

    private ReceiptRecording input() {
        return new ReceiptRecording("DT-2611-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT),
                "TK-OWNER1", "CN-BRANCH", "LOCAL-BANK", "PRIVATE-ACCOUNT-" + UUID.randomUUID(), new BigDecimal("123456"),
                "PRIVATE-REFERENCE-" + UUID.randomUUID(), null, UUID.randomUUID().toString(), UUID.randomUUID().toString());
    }
    private ReceiptRecording copy(ReceiptRecording input, BigDecimal amount, String reference, String key, String reason, String requestId) {
        return new ReceiptRecording(input.bookingCode(), input.customerAccountCode(), input.branchCode(), input.companyBankCode(),
                input.companyAccountNumber(), amount, reference, reason, key, requestId);
    }
    private ReceiptRecording managerInput(ReceiptRecording input, String reason) {
        var branch = ServiceCallerTestScope.asAdmin(() -> createBranch.create(CreateBranchCommand.from(10.76, 106.66, "Local receipt test", "Local address")));
        return new ReceiptRecording(input.bookingCode(), input.customerAccountCode(), branch.code(), input.companyBankCode(), input.companyAccountNumber(),
                input.amount(), input.bankTransactionReference(), reason, input.idempotencyKey(), input.requestId());
    }
    private CallerRef manager(String branch) {
        return new CallerRef("TK-ACTOR3", Set.of("BRANCH_MANAGER"), branches.findByCode(branch).orElseThrow().id());
    }
    private ReceiptRecordingRef record(CallerRef caller, ReceiptRecording input) {
        try (var scope = ServiceCallerTestScope.open(caller)) { return tx(() -> receipts.record(input)); }
    }
    private <T> T tx(Supplier<T> action) {
        var transaction = new TransactionTemplate(transactions); transaction.setTimeout(20);
        return transaction.execute(status -> action.get());
    }
    private void assertError(ErrorCode code, Runnable action) {
        assertEquals(code, assertThrows(DomainException.class, action::run).errorCode());
    }
    private void assertCounts(ReceiptRecording input, int receiptCount, int auditCount, int keysCount) {
        var row = SensitiveSql.execute(() -> jdbc.queryForMap(sql.load("sql/payment/count_receipt_recording_for_test.sql"),
                Map.of("booking", input.bookingCode())));
        assertEquals((long) receiptCount, row.get("receipts")); assertEquals((long) auditCount, row.get("audits"));
        // Keys có thể trỏ tới mã chưa tồn tại nếu transaction sai: truy vấn riêng bằng hash của key fixture.
        long count = SensitiveSql.execute(() -> jdbc.queryForObject(sql.load("sql/payment/count_receipt_key_for_test.sql"),
                Map.of("keyHash", ReceiptInput.digest(input.idempotencyKey()), "booking", input.bookingCode()), Long.class));
        assertEquals(keysCount, count);
    }
    private void assertCodeCount(String code, int expected) {
        assertEquals(expected, jdbc.queryForObject(sql.load("sql/audit/count_ledger_code_for_test.sql"), Map.of("code", code), Integer.class));
    }
    private List<Outcome> race(CallerRef firstCaller, ReceiptRecording first, CallerRef secondCaller, ReceiptRecording second) throws Exception {
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> compete(firstCaller, first, ready, start));
            var b = pool.submit(() -> compete(secondCaller, second, ready, start));
            try { assertTrue(ready.await(10, TimeUnit.SECONDS)); } finally { start.countDown(); }
            var outcomes = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
            assertNotEquals(outcomes.getFirst().pid, outcomes.getLast().pid);
            return outcomes;
        }
    }
    private Outcome compete(CallerRef caller, ReceiptRecording input, CountDownLatch ready, CountDownLatch start) {
        int[] pid = {0};
        try (var scope = ServiceCallerTestScope.open(caller)) {
            try {
                var result = tx(() -> {
                    pid[0] = jdbc.getJdbcTemplate().queryForObject("SELECT pg_backend_pid()", Integer.class);
                    ready.countDown();
                    try { assertTrue(start.await(10, TimeUnit.SECONDS)); }
                    catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); }
                    return receipts.record(input);
                });
                return new Outcome(pid[0], result, null);
            } catch (DomainException failure) { return new Outcome(pid[0], null, failure.errorCode()); }
        }
    }
    private void assertOneWinner(List<Outcome> outcomes, ErrorCode code) {
        assertEquals(1, outcomes.stream().filter(o -> o.failure == null).count());
        assertEquals(code, outcomes.stream().filter(o -> o.failure != null).findFirst().orElseThrow().failure);
    }
    private record Outcome(int pid, ReceiptRecordingRef result, ErrorCode failure) {}
}
