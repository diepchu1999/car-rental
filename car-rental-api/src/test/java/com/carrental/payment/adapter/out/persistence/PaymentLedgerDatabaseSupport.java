package com.carrental.payment.adapter.out.persistence;

import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SensitiveSqlFailure;
import com.carrental.shared.sql.SqlLoader;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

/** Fixture giả chỉ dành cho PostgreSQL Testcontainers; không dùng tài khoản hoặc DB local. */
abstract class PaymentLedgerDatabaseSupport {
    private static final AtomicLong SEQUENCE = new AtomicLong();
    static final String CREATED = "2026-11-20T03:00:00Z";
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sql;

    static String suffix(int length) { return "%0".concat(Integer.toString(length)).concat("d").formatted(SEQUENCE.incrementAndGet()); }
    String booking() { return "DT-2611-" + suffix(6); }
    long code(String type) { return code("TT-2611-" + suffix(8), type); }
    long code(String value, String type) {
        return insert("ledger_code", new MapSqlParameterSource("code", value).addValue("type", type));
    }
    MapSqlParameterSource receipt() {
        return new MapSqlParameterSource().addValue("booking", booking()).addValue("customer", "TK-000001")
                .addValue("branch", "CN-000001").addValue("bank", "LOCAL-TEST-BANK")
                .addValue("account", "0000123456").addValue("reference", "LOCAL-" + suffix(8))
                .addValue("amount", "100000").addValue("actor", "TK-000002").addValue("role", "ACCOUNTANT")
                .addValue("actingFor", null).addValue("reason", null).addValue("recordedAt", CREATED);
    }
    long insertReceipt(MapSqlParameterSource values) { return insert("receipt", withCode(values, "RECEIPT")); }
    MapSqlParameterSource due() {
        return new MapSqlParameterSource().addValue("booking", booking()).addValue("customer", "TK-000001")
                .addValue("branch", "CN-000001").addValue("amount", "100000").addValue("reason", "HOLD_EXPIRY")
                .addValue("sourceId", null).addValue("sourceAmount", null).addValue("createdAt", CREATED)
                .addValue("dueAt", "2026-11-25T16:59:59.999999Z").addValue("incomplete", false);
    }
    MapSqlParameterSource dueFor(long receiptId, MapSqlParameterSource receipt) {
        return due().addValue("booking", receipt.getValue("booking")).addValue("customer", receipt.getValue("customer"))
                .addValue("branch", receipt.getValue("branch")).addValue("amount", receipt.getValue("amount"))
                .addValue("reason", "CANCELLED_BOOKING_RECEIPT").addValue("sourceId", receiptId)
                .addValue("sourceAmount", receipt.getValue("amount"));
    }
    long insertDue(MapSqlParameterSource values) { return insert("refund_due", withCode(values, "REFUND_DUE")); }
    MapSqlParameterSource completion(long dueId) {
        return new MapSqlParameterSource().addValue("dueId", dueId).addValue("amount", "100000")
                .addValue("createdAt", CREATED).addValue("version", 1).addValue("nonce", "A".repeat(16))
                .addValue("ciphertext", "A".repeat(44)).addValue("actor", "TK-000002").addValue("role", "ACCOUNTANT")
                .addValue("completedAt", "2026-11-20T04:00:00Z");
    }
    long insertCompletion(MapSqlParameterSource values) { return insert("refund_completion", withCode(values, "REFUND_COMPLETION")); }
    private MapSqlParameterSource withCode(MapSqlParameterSource values, String type) {
        return new MapSqlParameterSource(values.getValues()).addValue("codeId", code(type));
    }
    long insert(String table, MapSqlParameterSource values) {
        return SensitiveSql.execute(() -> jdbc.queryForObject(sql.load("sql/payment/insert_" + table + "_for_test.sql"), values, Long.class));
    }
    void execute(String statement) {
        SensitiveSql.execute(() -> { jdbc.getJdbcTemplate().execute(statement); return null; });
    }
    void rejects(String state, String constraint, Runnable operation) {
        var failure = assertThrows(SensitiveSqlFailure.class, operation::run);
        assertEquals(state, failure.sqlState()); assertEquals(constraint, failure.constraint());
        assertNull(failure.getCause()); assertEquals(0, failure.getSuppressed().length);
    }
}
