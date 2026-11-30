package com.carrental.payment.adapter.out.persistence;

import com.carrental.PostgresTestConfiguration;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SensitiveSqlFailure;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;

/** BR-213/215/239: hai connection thật cùng ghi, giữ nguyên kết quả commit để kiểm đếm độc lập. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PaymentLedgerConcurrencyIntegrationTest extends PaymentLedgerDatabaseSupport {
    @Autowired PlatformTransactionManager transactions;

    @Test void sameBankTransactionFromTwoActorsCommitsExactlyOnce() throws Exception {
        // Phép thử đảo: chỉ bỏ comment dòng dưới trong Testcontainers, chạy riêng method rồi khôi phục.
        // execute("ALTER TABLE payment.receipt DROP CONSTRAINT uq_payment_receipt_bank_transaction");
        var first = receipt(); var second = receipt().addValue("booking", first.getValue("booking"))
                .addValue("reference", first.getValue("reference")).addValue("actor", "TK-000003");
        long codesBefore = countCodes();
        var outcomes = race(() -> insertReceipt(first), () -> insertReceipt(second));
        assertOneCommit(outcomes, "uq_payment_receipt_bank_transaction");
        assertEquals(1, receiptCount((String) first.getValue("booking")));
        assertEquals(codesBefore + 1, countCodes(), "Transaction thua phải rollback cả mã TT");
    }

    @Test void sameDueFromTwoActorsCompletesExactlyOnce() throws Exception {
        // Phép thử đảo: chỉ bỏ comment dòng dưới trong Testcontainers, chạy riêng method rồi khôi phục.
        // execute("ALTER TABLE payment.refund_completion DROP CONSTRAINT uq_payment_refund_completion_due");
        long dueId = inTransaction(() -> insertDue(due()));
        long codesBefore = countCodes();
        var outcomes = race(() -> insertCompletion(completion(dueId)),
                () -> insertCompletion(completion(dueId).addValue("actor", "TK-000003").addValue("role", "ADMIN")));
        assertOneCommit(outcomes, "uq_payment_refund_completion_due");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM payment.refund_completion WHERE refund_due_id=:id", Map.of("id", dueId), Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM payment.refund_due WHERE id=:id", Map.of("id", dueId), Integer.class));
        assertEquals(codesBefore + 1, countCodes());
    }

    @Test void distinctBankTransactionsForSameBookingBothCommit() throws Exception {
        var first = receipt(); var second = receipt().addValue("booking", first.getValue("booking"))
                .addValue("amount", "234567").addValue("actor", "TK-000003");
        var outcomes = race(() -> insertReceipt(first), () -> insertReceipt(second));
        assertTrue(outcomes.stream().allMatch(Outcome::committed));
        assertEquals(2, receiptCount((String) first.getValue("booking")));
        assertEquals(new BigDecimal("334567"), jdbc.queryForObject("SELECT sum(amount) FROM payment.receipt WHERE booking_code=:booking",
                Map.of("booking", first.getValue("booking")), BigDecimal.class));
    }

    @Test void cancellationAndExpiryCreateExactlyOneAggregateDue() throws Exception {
        var first = due(); var second = due().addValue("booking", first.getValue("booking"))
                .addValue("reason", "CUSTOMER_CANCELLATION");
        var outcomes = race(() -> insertDue(first), () -> insertDue(second));
        assertOneCommit(outcomes, "uq_payment_refund_due_cancellation");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM payment.refund_due WHERE booking_code=:booking",
                Map.of("booking", first.getValue("booking")), Integer.class));
    }

    @Test void sameReceiptCreatesExactlyOneDue() throws Exception {
        var receipt = receipt(); long receiptId = inTransaction(() -> insertReceipt(receipt));
        var outcomes = race(() -> insertDue(dueFor(receiptId, receipt)), () -> insertDue(dueFor(receiptId, receipt)));
        assertOneCommit(outcomes, "uq_payment_refund_due_receipt");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM payment.refund_due WHERE source_receipt_id=:id",
                Map.of("id", receiptId), Integer.class));
    }

    @Test void orphanCodeCannotCommitAndWholeTransactionRollsBack() {
        long codesBefore = countCodes();
        rejects("23514", "chk_payment_code_has_entry", () -> inTransaction(() -> code("RECEIPT")));
        assertEquals(codesBefore, countCodes());
    }

    private long countCodes() { return jdbc.getJdbcTemplate().queryForObject("SELECT count(*) FROM payment.ledger_code", Long.class); }
    private int receiptCount(String booking) {
        return jdbc.queryForObject("SELECT count(*) FROM payment.receipt WHERE booking_code=:booking", Map.of("booking", booking), Integer.class);
    }
    private <T> T inTransaction(Supplier<T> action) {
        var tx = new TransactionTemplate(transactions); tx.setTimeout(20);
        // Bao cả commit để lỗi constraint deferred cũng không lộ SQL/detail.
        return SensitiveSql.execute(() -> tx.execute(status -> action.get()));
    }
    private List<Outcome> race(Supplier<Long> first, Supplier<Long> second) throws Exception {
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> compete(first, ready, start));
            var b = pool.submit(() -> compete(second, ready, start));
            try { assertTrue(ready.await(10, TimeUnit.SECONDS)); } finally { start.countDown(); }
            return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        }
    }
    private Outcome compete(Supplier<Long> action, CountDownLatch ready, CountDownLatch start) {
        try {
            inTransaction(() -> {
                execute("SELECT 1"); // Mỗi contender giữ connection riêng trước khi cùng được thả.
                ready.countDown();
                try { assertTrue(start.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new AssertionError(error); }
                return action.get();
            });
            return new Outcome(true, null, null);
        } catch (SensitiveSqlFailure failure) {
            return new Outcome(false, failure.sqlState(), failure.constraint());
        }
    }
    private void assertOneCommit(List<Outcome> outcomes, String constraint) {
        assertEquals(1, outcomes.stream().filter(Outcome::committed).count(), "Exactly one transaction must commit");
        var rejected = outcomes.stream().filter(outcome -> !outcome.committed()).findFirst().orElseThrow();
        assertEquals("23505", rejected.state()); assertEquals(constraint, rejected.constraint());
    }
    private record Outcome(boolean committed, String state, String constraint) { }
}
