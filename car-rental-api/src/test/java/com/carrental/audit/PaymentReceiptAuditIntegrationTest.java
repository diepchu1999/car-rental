package com.carrental.audit;

import com.carrental.PostgresTestConfiguration;
import com.carrental.audit.api.AuditDirectory;
import com.carrental.audit.api.PaymentReceiptAudit;
import com.carrental.audit.application.port.out.WriteAuditEventPort;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SensitiveSqlFailure;
import com.carrental.shared.sql.SqlLoader;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** BR-213/217: gọi cổng thật, cùng transaction với fixture khoản thu V018; không đụng DB local. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PaymentReceiptAuditIntegrationTest {
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final Instant AT = Instant.parse("2026-11-26T03:00:00.123456Z");
    @Autowired AuditDirectory audit;
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sql;
    @Autowired PlatformTransactionManager transactions;
    @Autowired Environment environment;
    @MockitoSpyBean WriteAuditEventPort writes;

    @ParameterizedTest @ValueSource(strings = {"ACCOUNTANT", "ADMIN", "BRANCH_MANAGER"})
    void commitsReceiptAndCompleteAuditTogether(String role) {
        var event = event(role);
        tx(() -> { insertReceipt(event); audit.recordPaymentReceipt(event); return null; });
        assertEquals(1, countReceipt(event));
        var rows = SensitiveSql.execute(() -> jdbc.queryForList(sql.load("sql/audit/read_payment_event_for_test.sql"),
                Map.of("code", event.receiptCode())));
        assertEquals(1, rows.size());
        var row = rows.getFirst();
        assertEquals(event.actorAccountCode(), row.get("actor_account_code"));
        assertEquals(event.subjectAccountCode(), row.get("subject_account_code"));
        assertEquals(event.receiptCode(), row.get("resource_code"));
        assertEquals(event.bookingCode(), row.get("booking_code"));
        assertEquals(event.amount(), row.get("amount"));
        assertEquals(AT, ((Timestamp) row.get("occurred_at")).toInstant());
        assertEquals(event.requestId(), row.get("request_id"));
        assertEquals(role, row.get("actor_role"));
        assertEquals(event.overrideReason(), row.get("override_reason"));
        boolean manager = role.equals("BRANCH_MANAGER");
        assertEquals(manager ? "ACCOUNTANT" : null, row.get("acting_for_role"));
        assertEquals(manager ? "PAYMENT_RECEIPT_RECORDED_ON_BEHALF" : "PAYMENT_RECEIPT_RECORDED", row.get("action"));
    }

    @Test void refusesCallWithoutTransaction() {
        var event = event("ADMIN");
        assertThrows(IllegalTransactionStateException.class, () -> audit.recordPaymentReceipt(event));
        assertEquals(0, countAudit(event));
    }

    @Test void callerRollbackRemovesReceiptAuditAndPublicCode() {
        var event = event("ADMIN");
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            insertReceipt(event);
            audit.recordPaymentReceipt(event);
            status.setRollbackOnly();
        });
        assertEquals(0, countAudit(event));
        assertEquals(0, countReceipt(event));
        assertEquals(0, countCode(event));
    }

    @Test void failureAfterActualAuditInsertRollsBackEntireReceiptTransaction() {
        var event = event("ADMIN");
        doAnswer(call -> { call.callRealMethod(); throw new IllegalStateException("Injected after real audit insert."); })
                .when(writes).insertPaymentReceipt(any());
        try {
            assertThrows(IllegalStateException.class, () -> tx(() -> {
                insertReceipt(event); audit.recordPaymentReceipt(event); return null;
            }));
        } finally { reset(writes); }
        assertEquals(0, countAudit(event));
        assertEquals(0, countReceipt(event));
        assertEquals(0, countCode(event));
    }

    @Test void commitFailureAlsoRollsBackAudit() {
        var event = event("ADMIN");
        var failure = assertThrows(SensitiveSqlFailure.class, () -> SensitiveSql.execute(() -> tx(() -> {
            insertCode(event); // Cố tình không thêm receipt: deferred constraint V018 chỉ nổ lúc COMMIT.
            audit.recordPaymentReceipt(event);
            return null;
        })));
        assertEquals("23514", failure.sqlState());
        assertEquals("chk_payment_code_has_entry", failure.constraint());
        assertEquals(0, countAudit(event));
        assertEquals(0, countCode(event));
    }

    @ParameterizedTest
    @CsvSource(value = {
            "amount|0|chk_audit_payment_details", "amount|-1|chk_audit_payment_details",
            "amount|0.5|chk_audit_payment_details", "amount|NaN|chk_audit_payment_details",
            "amount|Infinity|chk_audit_payment_details", "amount|-Infinity|chk_audit_payment_details",
            "amount|NULL|chk_audit_payment_details", "booking|NULL|chk_audit_payment_details",
            "booking|bad|chk_audit_payment_details", "role|NULL|chk_audit_payment_details",
            "role|CUSTOMER|chk_audit_payment_details", "role|BRANCH_STAFF|chk_audit_payment_details",
            "role|BRANCH_MANAGER|chk_audit_payment_details", "reason|unexpected|chk_audit_payment_details",
            "actingFor|ACCOUNTANT|chk_audit_payment_details", "resource|GT-ABC123|chk_audit_resource",
            "resource|TT-2613-ABCDEFGH|chk_audit_resource",
            "action|PAYMENT_UNKNOWN|chk_audit_action"}, delimiter = '|', nullValues = "NULL")
    void databaseRejectsMalformedDirectReceipt(String field, String value, String constraint) {
        var parameters = parameters(event("ACCOUNTANT")).addValue(field, value);
        assertSqlFailure("23514", constraint, () -> tx(() -> rawInsert(parameters)));
    }

    @ParameterizedTest
    @CsvSource(value = {"reason|NULL", "reason|'   '", "actingFor|NULL", "actingFor|ADMIN",
            "actingFor|TK-ACTOR2", "role|ADMIN"}, delimiter = '|', nullValues = "NULL")
    void databaseRejectsMalformedOverride(String field, String value) {
        assertSqlFailure("23514", "chk_audit_payment_details",
                () -> tx(() -> rawInsert(parameters(event("BRANCH_MANAGER")).addValue(field, value))));
    }

    @Test void databaseRejectsControlCharactersAndOversizedReason() {
        for (var reason : List.of("secret\nforged", "x".repeat(1025))) {
            assertSqlFailure("23514", "chk_audit_payment_details",
                    () -> tx(() -> rawInsert(parameters(event("BRANCH_MANAGER")).addValue("reason", reason))));
        }
    }

    @Test void documentAuditCannotSmugglePaymentMetadata() {
        var parameters = parameters(event("ADMIN")).addValue("action", "DOCUMENT_VIEW_OPENED")
                .addValue("resource", "GT-ABC123");
        assertSqlFailure("23514", "chk_audit_payment_details", () -> tx(() -> rawInsert(parameters)));
    }

    /** V028 chỉ chấp nhận đúng mã TT và metadata truy vết cho một lượt xem tài khoản. */
    @ParameterizedTest
    @CsvSource(value = {"resource|GT-ABC123|chk_audit_resource", "resource|TT-2613-ABCDEFGH|chk_audit_resource",
            "reason|unexpected|chk_audit_payment_details"}, delimiter = '|')
    void databaseRejectsMalformedBankAccountView(String field, String value, String constraint) {
        var parameters = parameters(event("ADMIN")).addValue("action", "BANK_ACCOUNT_VIEWED")
                .addValue("booking", null).addValue("amount", null).addValue("role", null)
                .addValue(field, value);
        assertSqlFailure("23514", constraint, () -> tx(() -> rawInsert(parameters)));
    }

    @ParameterizedTest @ValueSource(strings = {"update_event", "delete_event", "truncate_events"})
    void paymentAuditRemainsAppendOnly(String attack) {
        var event = event("ADMIN");
        tx(() -> { audit.recordPaymentReceipt(event); return null; });
        assertSqlFailure("23514", "chk_audit_event_append_only", () -> tx(() -> SensitiveSql.execute(() ->
                jdbc.update(sql.load("sql/audit/" + attack + ".sql"), Map.of("requestId", event.requestId())))));
        assertEquals(1, countAudit(event));
    }

    @Test void concurrentActorsCannotAuditOneReceiptTwice() throws Exception {
        // Phép thử đảo: bỏ comment chỉ trong Testcontainers, chạy riêng method rồi khôi phục.
        // jdbc.getJdbcTemplate().execute("DROP INDEX audit.uq_audit_payment_receipt");
        var first = event("ACCOUNTANT");
        tx(() -> insertReceipt(first));
        var second = new PaymentReceiptAudit("TK-ACTOR2", first.subjectAccountCode(), first.receiptCode(),
                first.bookingCode(), first.amount(), first.recordedAt(), UUID.randomUUID().toString(),
                "BRANCH_MANAGER", "Local test substitute");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> compete(first, ready, start));
            var b = pool.submit(() -> compete(second, ready, start));
            try { assertTrue(ready.await(10, TimeUnit.SECONDS)); } finally { start.countDown(); }
            var outcomes = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
            assertNotEquals(outcomes.get(0).pid(), outcomes.get(1).pid());
            assertEquals(1, outcomes.stream().filter(Outcome::committed).count());
            var loser = outcomes.stream().filter(o -> !o.committed()).findFirst().orElseThrow();
            assertEquals("23505", loser.state());
            assertEquals("uq_audit_payment_receipt", loser.constraint());
        }
        assertEquals(1, countAudit(first));
        assertEquals(1, countReceipt(first));
    }

    @Test void hidesOverrideReasonFromSqlBindsAndFailureLogs() {
        var original = event("BRANCH_MANAGER");
        String sentinel = "PRIVATE-PAYMENT-REASON-" + UUID.randomUUID();
        var event = new PaymentReceiptAudit(original.actorAccountCode(), original.subjectAccountCode(),
                original.receiptCode(), original.bookingCode(), original.amount(), original.recordedAt(),
                original.requestId(), original.actorRole(), sentinel);
        var root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        var binds = (Logger) LoggerFactory.getLogger("org.springframework.jdbc.core.StatementCreatorUtils");
        var previous = binds.getLevel();
        var logs = new ListAppender<ILoggingEvent>();
        logs.setContext(root.getLoggerContext()); logs.start(); root.addAppender(logs);
        binds.setLevel(Level.TRACE);
        try {
            // Không bọc transaction bằng SensitiveSql: chính production adapter phải che dữ liệu.
            tx(() -> { audit.recordPaymentReceipt(event); return null; });
            var failure = assertThrows(SensitiveSqlFailure.class, () -> tx(() -> {
                audit.recordPaymentReceipt(event); return null;
            }));
            assertEquals("23505", failure.sqlState());
            assertNull(failure.getCause()); assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(sentinel));
            String captured = logs.list.stream().map(item -> item.getFormattedMessage()
                    + (item.getThrowableProxy() == null ? "" : ThrowableProxyUtil.asString(item.getThrowableProxy())))
                    .collect(java.util.stream.Collectors.joining("\n"));
            assertFalse(captured.contains(sentinel));
            var p6 = logs.list.stream().filter(item -> item.getLoggerName().equals("p6spy")).toList();
            if (environment.acceptsProfiles(Profiles.of("sql-log"))) {
                assertFalse(p6.isEmpty());
                assertTrue(p6.stream().anyMatch(item -> item.getFormattedMessage().contains("[REDACTED sensitive SQL]")));
            } else assertTrue(p6.isEmpty());
        } finally { binds.setLevel(previous); root.detachAppender(logs); logs.stop(); }
    }

    private PaymentReceiptAudit event(String role) {
        long seq = SEQUENCE.incrementAndGet();
        return new PaymentReceiptAudit("TK-ACTOR1", "TK-OWNER1", "TT-2611-%08d".formatted(seq),
                "DT-2611-%06d".formatted(seq), new BigDecimal("123456"), AT, UUID.randomUUID().toString(),
                role, role.equals("BRANCH_MANAGER") ? "Local test substitute" : null);
    }
    private MapSqlParameterSource parameters(PaymentReceiptAudit event) {
        boolean manager = event.actorRole().equals("BRANCH_MANAGER");
        return new MapSqlParameterSource().addValue("actor", event.actorAccountCode())
                .addValue("subject", event.subjectAccountCode()).addValue("resource", event.receiptCode())
                .addValue("booking", event.bookingCode()).addValue("amount", event.amount().toPlainString())
                .addValue("at", event.recordedAt().toString()).addValue("requestId", event.requestId())
                .addValue("role", event.actorRole()).addValue("actingFor", manager ? "ACCOUNTANT" : null)
                .addValue("reason", event.overrideReason())
                .addValue("action", manager ? "PAYMENT_RECEIPT_RECORDED_ON_BEHALF" : "PAYMENT_RECEIPT_RECORDED");
    }
    private int rawInsert(MapSqlParameterSource parameters) {
        return SensitiveSql.execute(() -> jdbc.update(sql.load("sql/audit/insert_payment_event_for_test.sql"), parameters));
    }
    private long insertCode(PaymentReceiptAudit event) {
        return SensitiveSql.execute(() -> jdbc.queryForObject(sql.load("sql/payment/insert_ledger_code_for_test.sql"),
                Map.of("code", event.receiptCode(), "type", "RECEIPT"), Long.class));
    }
    private long insertReceipt(PaymentReceiptAudit event) {
        var params = parameters(event).addValue("codeId", insertCode(event))
                .addValue("customer", event.subjectAccountCode()).addValue("branch", "CN-BRANCH")
                .addValue("bank", "LOCAL-TEST").addValue("account", "000000")
                .addValue("reference", event.receiptCode()).addValue("recordedAt", event.recordedAt().toString());
        return SensitiveSql.execute(() -> jdbc.queryForObject(sql.load("sql/payment/insert_receipt_for_test.sql"), params, Long.class));
    }
    private int countAudit(PaymentReceiptAudit event) {
        return jdbc.queryForObject(sql.load("sql/audit/count_payment_event_for_test.sql"), Map.of("code", event.receiptCode()), Integer.class);
    }
    private int countReceipt(PaymentReceiptAudit event) {
        return jdbc.queryForObject(sql.load("sql/audit/count_receipt_for_test.sql"), Map.of("booking", event.bookingCode()), Integer.class);
    }
    private int countCode(PaymentReceiptAudit event) {
        return jdbc.queryForObject(sql.load("sql/audit/count_ledger_code_for_test.sql"), Map.of("code", event.receiptCode()), Integer.class);
    }
    private <T> T tx(Supplier<T> action) {
        var transaction = new TransactionTemplate(transactions); transaction.setTimeout(20);
        return transaction.execute(status -> action.get());
    }
    private void assertSqlFailure(String state, String constraint, Runnable action) {
        var failure = assertThrows(SensitiveSqlFailure.class, action::run);
        assertEquals(state, failure.sqlState()); assertEquals(constraint, failure.constraint());
    }
    private Outcome compete(PaymentReceiptAudit event, CountDownLatch ready, CountDownLatch start) {
        int[] pid = {0};
        try {
            tx(() -> {
                pid[0] = jdbc.getJdbcTemplate().queryForObject("SELECT pg_backend_pid()", Integer.class);
                ready.countDown();
                try { assertTrue(start.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AssertionError(e); }
                audit.recordPaymentReceipt(event); return null;
            });
            return new Outcome(true, pid[0], null, null);
        } catch (SensitiveSqlFailure e) { return new Outcome(false, pid[0], e.sqlState(), e.constraint()); }
    }
    private record Outcome(boolean committed, int pid, String state, String constraint) {}
}
