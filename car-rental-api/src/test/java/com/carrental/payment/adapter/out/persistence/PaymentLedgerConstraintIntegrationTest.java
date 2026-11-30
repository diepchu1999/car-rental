package com.carrental.payment.adapter.out.persistence;

import com.carrental.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** BR-213/215/217/239: phá hoại trực tiếp PostgreSQL, không dựa vào validation ứng dụng. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional
class PaymentLedgerConstraintIntegrationTest extends PaymentLedgerDatabaseSupport {
    @Test void allowsReceiptDueAndCompletionWithoutChangingOriginalRows() {
        var receipt = receipt(); long receiptId = insertReceipt(receipt);
        var due = dueFor(receiptId, receipt).addValue("incomplete", true);
        long dueId = insertDue(due); long completionId = insertCompletion(completion(dueId));
        execute("SET CONSTRAINTS ALL IMMEDIATE");
        assertTrue(receiptId > 0 && dueId > 0 && completionId > 0);
        assertEquals(true, jdbc.queryForObject("SELECT calendar_incomplete FROM payment.refund_due WHERE id=:id", Map.of("id", dueId), Boolean.class));
    }
    @Test void allowsDueWithoutCustomerBankAndWithIncompleteCalendar() {
        long dueId = insertDue(due().addValue("incomplete", true));
        execute("SET CONSTRAINTS ALL IMMEDIATE");
        assertTrue(dueId > 0); // Không cần hàng identity.bank_account, không điền ngân hàng giả.
    }
    @ParameterizedTest @ValueSource(strings = {"ACCOUNTANT", "ADMIN", "BRANCH_MANAGER"})
    void acceptsAuthorizedReceiptActor(String role) {
        var params = receipt().addValue("role", role);
        if (role.equals("BRANCH_MANAGER")) params.addValue("actingFor", "ACCOUNTANT").addValue("reason", "Local test substitute");
        insertReceipt(params); execute("SET CONSTRAINTS ALL IMMEDIATE");
    }
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.5", "100000.01", "NaN", "Infinity", "-Infinity"})
    void rejectsInvalidReceiptAmount(String amount) {
        rejects("23514", "chk_payment_receipt_amount", () -> insertReceipt(receipt().addValue("amount", amount)));
    }
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.5", "NaN", "Infinity", "-Infinity"})
    void rejectsInvalidDueAmount(String amount) {
        rejects("23514", "chk_payment_refund_due_amount", () -> insertDue(due().addValue("amount", amount)));
    }
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.5", "NaN", "Infinity", "-Infinity"})
    void rejectsInvalidCompletionAmount(String amount) {
        long dueId = insertDue(due());
        rejects("23514", "chk_payment_refund_completion_amount", () -> insertCompletion(completion(dueId).addValue("amount", amount)));
    }
    @ParameterizedTest @CsvSource(value = {
            "BRANCH_MANAGER|NULL|Local reason", "BRANCH_MANAGER|ACCOUNTANT|NULL", "BRANCH_MANAGER|ACCOUNTANT|'   '",
            "BRANCH_MANAGER|ADMIN|Local reason", "ACCOUNTANT|ACCOUNTANT|Local reason", "ADMIN|NULL|Local reason",
            "CUSTOMER|NULL|NULL", "BRANCH_STAFF|NULL|NULL", "DOCUMENT_VERIFIER|NULL|NULL"}, delimiter = '|', nullValues = "NULL")
    void rejectsInvalidSubstitutionOrRole(String role, String actingFor, String reason) {
        rejects("23514", "chk_payment_receipt_override", () -> insertReceipt(receipt().addValue("role", role)
                .addValue("actingFor", actingFor).addValue("reason", reason)));
    }
    @ParameterizedTest @CsvSource({"booking,bad,chk_payment_receipt_booking", "customer,bad,chk_payment_receipt_customer",
            "branch,bad,chk_payment_receipt_branch", "actor,bad,chk_payment_receipt_actor", "recordedAt,infinity,chk_payment_receipt_time",
            "bank,' ',chk_payment_receipt_bank", "account,' ',chk_payment_receipt_bank", "reference,' ',chk_payment_receipt_reference"})
    void rejectsInvalidReceiptMetadata(String field, String value, String constraint) {
        rejects("23514", constraint, () -> insertReceipt(receipt().addValue(field, value)));
    }
    @ParameterizedTest @CsvSource({"bank,65,chk_payment_receipt_bank", "account,129,chk_payment_receipt_bank", "reference,257,chk_payment_receipt_reference",
            "reason,1025,chk_payment_receipt_override"})
    void rejectsOversizedIndexedValuesAndReason(String field, int size, String constraint) {
        var params = receipt().addValue("role", "BRANCH_MANAGER").addValue("actingFor", "ACCOUNTANT").addValue("reason", "Local reason");
        rejects("23514", constraint, () -> insertReceipt(params.addValue(field, "X".repeat(size))));
    }
    @Test void rejectsControlCharactersInBankReference() {
        rejects("23514", "chk_payment_receipt_reference", () -> insertReceipt(receipt().addValue("reference", "Local\nreference")));
    }
    @Test void rejectsDuplicateBankReferenceAcrossActors() {
        var params = receipt(); insertReceipt(params);
        rejects("23505", "uq_payment_receipt_bank_transaction", () -> insertReceipt(params.addValue("actor", "TK-000003")));
    }
    @Test void permitsSameReferenceForDifferentCompanyAccounts() {
        var params = receipt(); insertReceipt(params);
        insertReceipt(params.addValue("account", "0000654321"));
        insertReceipt(params.addValue("bank", "LOCAL-OTHER-BANK"));
        execute("SET CONSTRAINTS ALL IMMEDIATE");
    }
    @ParameterizedTest @ValueSource(strings = {"TT-2613-AAAAAAAA", "TT-2600-AAAAAAAA", "TT-2611-AAAAAA", "TT-2611-aaaaaaaa", "42"})
    void rejectsInvalidPublicCode(String code) { rejects("23514", "chk_payment_ledger_code", () -> code(code, "RECEIPT")); }
    @Test void rejectsDuplicatePublicCodeAcrossKinds() {
        String value = "TT-2611-" + suffix(8); code(value, "RECEIPT");
        rejects("23505", "uq_payment_ledger_code", () -> code(value, "REFUND_DUE"));
    }
    @Test void rejectsWrongRegistryKind() {
        long wrong = code("REFUND_DUE");
        rejects("23503", "fk_payment_receipt_code", () -> insert("receipt", receipt().addValue("codeId", wrong)));
    }
    @Test void rejectsOrphanCodeAtDeferredConstraintCheck() {
        code("RECEIPT");
        rejects("23514", "chk_payment_code_has_entry", () -> execute("SET CONSTRAINTS ALL IMMEDIATE"));
    }
    @Test void rejectsUnknownEntryKind() { rejects("23514", "chk_payment_ledger_type", () -> code("UNKNOWN")); }
    @ParameterizedTest @CsvSource({"booking,DT-2611-ZZZZZZ", "customer,TK-ZZZZZZ", "branch,CN-ZZZZZZ", "sourceAmount,200000"})
    void rejectsRefundForDifferentReceiptContext(String field, String value) {
        var receipt = receipt(); long receiptId = insertReceipt(receipt);
        rejects("23503", "fk_payment_refund_due_receipt", () -> insertDue(dueFor(receiptId, receipt).addValue(field, value)));
    }
    @Test void rejectsRefundLargerThanItsReceipt() {
        var receipt = receipt(); long receiptId = insertReceipt(receipt);
        rejects("23514", "chk_payment_refund_due_source", () -> insertDue(dueFor(receiptId, receipt).addValue("amount", "100001")));
    }
    @Test void rejectsSecondDueForOneReceipt() {
        var receipt = receipt(); long receiptId = insertReceipt(receipt); var due = dueFor(receiptId, receipt); insertDue(due);
        rejects("23505", "uq_payment_refund_due_receipt", () -> insertDue(due));
    }
    @Test void rejectsCancellationAndExpiryRefundForSameBooking() {
        var due = due(); insertDue(due);
        rejects("23505", "uq_payment_refund_due_cancellation", () -> insertDue(due.addValue("reason", "CUSTOMER_CANCELLATION")));
    }
    @ParameterizedTest @ValueSource(strings = {"EXCESS_RECEIPT", "CANCELLED_BOOKING_RECEIPT", "UNKNOWN"})
    void rejectsMissingReceiptSource(String reason) {
        rejects("23514", "chk_payment_refund_due_source", () -> insertDue(due().addValue("reason", reason)));
    }
    @Test void rejectsPartiallyMissingSourcePair() {
        var receipt = receipt(); long id = insertReceipt(receipt);
        rejects("23514", "chk_payment_refund_due_source", () -> insertDue(dueFor(id, receipt).addValue("sourceAmount", null)));
    }
    @ParameterizedTest @ValueSource(strings = {"2026-11-25T17:00:00Z", "2026-11-25T16:59:59Z", "2026-11-19T16:59:59.999999Z", "infinity"})
    void rejectsInvalidFrozenDeadline(String value) {
        rejects("23514", "chk_payment_refund_due_time", () -> insertDue(due().addValue("dueAt", value)));
    }
    @Test void rejectsUnspecifiedCalendarCoverage() {
        rejects("23502", "-", () -> insertDue(due().addValue("incomplete", null)));
    }
    @Test void rejectsCompletionAmountDifferentFromDue() {
        long id = insertDue(due());
        rejects("23503", "fk_payment_refund_completion_due", () -> insertCompletion(completion(id).addValue("amount", "99999")));
    }
    @Test void rejectsSecondCompletionForOneDue() {
        long id = insertDue(due()); insertCompletion(completion(id));
        rejects("23505", "uq_payment_refund_completion_due", () -> insertCompletion(completion(id).addValue("actor", "TK-000003")));
    }
    @ParameterizedTest @ValueSource(strings = {"BRANCH_MANAGER", "BRANCH_STAFF", "CUSTOMER", "DOCUMENT_VERIFIER"})
    void rejectsUnauthorizedCompletionActor(String role) {
        long id = insertDue(due());
        rejects("23514", "chk_payment_refund_completion_actor", () -> insertCompletion(completion(id).addValue("role", role)));
    }
    @ParameterizedTest @ValueSource(strings = {"ACCOUNTANT", "ADMIN"})
    void acceptsAuthorizedCompletionActor(String role) {
        long id = insertDue(due()); insertCompletion(completion(id).addValue("role", role)); execute("SET CONSTRAINTS ALL IMMEDIATE");
    }
    @ParameterizedTest @CsvSource({"version,0", "nonce,bad", "ciphertext,bad"})
    void rejectsInvalidEncryptedDestination(String field, String value) {
        long id = insertDue(due());
        rejects("23514", "chk_payment_refund_completion_destination", () -> insertCompletion(completion(id)
                .addValue(field, field.equals("version") ? Integer.parseInt(value) : value)));
    }
    @Test void rejectsCompletionWithoutDestination() {
        long id = insertDue(due());
        rejects("23502", "-", () -> insertCompletion(completion(id).addValue("ciphertext", null)));
    }
    @Test void rejectsCompletionBeforeDueWasCreated() {
        long id = insertDue(due());
        rejects("23514", "chk_payment_refund_completion_time", () -> insertCompletion(completion(id).addValue("completedAt", "2026-11-19T03:00:00Z")));
    }
    @ParameterizedTest @CsvSource({"ledger_code,UPDATE", "ledger_code,DELETE", "ledger_code,TRUNCATE", "receipt,UPDATE", "receipt,DELETE", "receipt,TRUNCATE",
            "refund_due,UPDATE", "refund_due,DELETE", "refund_due,TRUNCATE", "refund_completion,UPDATE", "refund_completion,DELETE", "refund_completion,TRUNCATE"})
    void rejectsEveryLedgerMutationEvenWhenNoRowsMatch(String table, String operation) {
        // Tên bảng và thao tác chỉ lấy từ CsvSource cố định phía trên, không nhận đầu vào người dùng.
        String statement = switch (operation) {
            case "UPDATE" -> "UPDATE payment." + table + " SET "
                    + (table.equals("ledger_code") ? "code=code" : "amount=amount") + " WHERE false";
            case "DELETE" -> "DELETE FROM payment." + table + " WHERE false";
            default -> "TRUNCATE payment." + table + " CASCADE";
        };
        rejects("23514", "chk_payment_ledger_append_only", () -> execute(statement));
    }
    @Test void rejectsMutationOfExistingLedgerEntry() {
        // Phép thử đảo chỉ trong Testcontainers: bỏ comment dòng dưới, chạy riêng method rồi khôi phục.
        // execute("DROP TRIGGER trg_payment_receipt_append_only ON payment.receipt");
        long id = insertReceipt(receipt());
        rejects("23514", "chk_payment_ledger_append_only", () -> execute("UPDATE payment.receipt SET amount=1 WHERE id=" + id));
    }
    @Test void keepsForeignKeysWithinPayment() {
        var count = jdbc.getJdbcTemplate().queryForObject("""
                SELECT count(*) FROM pg_constraint c
                JOIN pg_class child ON child.oid=c.conrelid JOIN pg_namespace cn ON cn.oid=child.relnamespace
                JOIN pg_class parent ON parent.oid=c.confrelid JOIN pg_namespace pn ON pn.oid=parent.relnamespace
                WHERE c.contype='f' AND cn.nspname='payment' AND pn.nspname <> 'payment'
                """, Integer.class);
        assertEquals(0, count);
    }
}
