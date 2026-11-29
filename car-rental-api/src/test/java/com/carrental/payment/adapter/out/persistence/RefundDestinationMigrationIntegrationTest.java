package com.carrental.payment.adapter.out.persistence;

import com.carrental.PostgresTestConfiguration;
import com.carrental.shared.sql.SensitiveSql;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;

/** Kiểm nâng V026 có dữ liệu sang khoá chính số, giữ UUID và nội dung phong bì đã lưu. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.flyway.target=26")
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RefundDestinationMigrationIntegrationTest extends PaymentLedgerDatabaseSupport {
    private static final String INSERT = """
            INSERT INTO payment.refund_destination_snapshot
              (reference, refund_due_id, destination_key_version, destination_nonce, destination_ciphertext,
               prepared_by_account_code, prepared_at)
            VALUES (:reference, :due, 1, :nonce, :ciphertext, 'TK-000002', CAST(:at AS timestamptz))
            """;
    private static final String READ = """
            SELECT reference, refund_due_id, destination_key_version, destination_nonce, destination_ciphertext,
                   prepared_by_account_code, prepared_at
            FROM payment.refund_destination_snapshot WHERE reference = :reference
            """;
    @Autowired private Flyway flyway;
    @Autowired private PlatformTransactionManager transactions;

    /** Hàng đã lưu nhận ID tự sinh. UUID tiếp tục tra được và PostgreSQL vẫn chặn dùng trùng. */
    @Test
    void preservesPreparedDestinationAndAddsIdentityWithoutChangingPublicReference() {
        var tx = new TransactionTemplate(transactions);
        long dueId = tx.execute(status -> insertDue(due()));
        var reference = UUID.randomUUID();
        var parameters = snapshot(reference, dueId);
        jdbc.update(INSERT, parameters);
        var before = jdbc.queryForMap(READ, parameters);

        var upgraded = Flyway.configure().configuration(flyway.getConfiguration()).target("27").load();
        assertEquals(1, upgraded.migrate().migrationsExecuted);
        assertTrue(before.equals(jdbc.queryForMap(READ, parameters)), "Migration changed a prepared destination.");
        String keyColumns = jdbc.queryForObject("""
                SELECT kcu.column_name FROM information_schema.key_column_usage kcu
                JOIN information_schema.table_constraints tc
                  ON tc.constraint_schema = kcu.constraint_schema AND tc.constraint_name = kcu.constraint_name
                WHERE tc.table_schema = 'payment' AND tc.table_name = 'refund_destination_snapshot'
                  AND tc.constraint_type = 'PRIMARY KEY'
                """, Map.of(), String.class);
        assertEquals("id", keyColumns);
        Long existingId = jdbc.queryForObject("""
                SELECT id FROM payment.refund_destination_snapshot WHERE reference = :reference
                """, parameters, Long.class);
        Long newId = jdbc.queryForObject(INSERT + " RETURNING id", snapshot(UUID.randomUUID(), dueId), Long.class);
        assertTrue(existingId > 0 && newId > 0);
        assertNotEquals(existingId, newId);
        rejects("23505", "uq_payment_refund_destination_reference",
                () -> SensitiveSql.execute(() -> jdbc.update(INSERT, parameters)));
    }

    /** Nội dung giả qua đúng các check kích thước. Phép kiểm so nguyên bản mã, không giải mã dữ liệu thử. */
    private static Map<String, Object> snapshot(UUID reference, long dueId) {
        return Map.of("reference", reference, "due", dueId, "nonce", "A".repeat(16),
                "ciphertext", "A".repeat(44), "at", CREATED);
    }
}
