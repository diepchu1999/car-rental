package com.carrental.audit.domain;

import com.carrental.audit.api.PaymentReceiptAudit;
import com.carrental.audit.application.command.RecordPaymentReceiptAuditCommand;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class PaymentReceiptAuditEventTest {
    private static final Instant AT = Instant.parse("2026-11-26T03:00:00.123456Z");
    private PaymentReceiptAuditEvent event(String role, String reason, BigDecimal amount) {
        return new PaymentReceiptAuditEvent("TK-ACTOR1", "TK-OWNER1", "TT-2611-ABCDEFGH",
                "DT-2611-ABC123", amount, AT, "request-test", role, reason);
    }

    @ParameterizedTest @ValueSource(strings = {"ACCOUNTANT", "ADMIN"})
    void recordsDirectReceiptWithoutOverrideMetadata(String role) {
        var value = event(role, null, new BigDecimal("100000.00"));
        assertEquals("PAYMENT_RECEIPT_RECORDED", value.action());
        assertNull(value.actingForRole());
        assertNull(value.overrideReason());
        assertEquals(AT, value.occurredAt());
    }

    @Test void derivesAccountantRoleForManagerAndPreservesReason() {
        var value = event("BRANCH_MANAGER", "Kế toán chưa xử lý", BigDecimal.ONE);
        assertEquals("PAYMENT_RECEIPT_RECORDED_ON_BEHALF", value.action());
        assertEquals("ACCOUNTANT", value.actingForRole());
        assertEquals("Kế toán chưa xử lý", value.overrideReason());
    }

    @ParameterizedTest @ValueSource(strings = {"CUSTOMER", "BRANCH_STAFF", "DOCUMENT_VERIFIER", "", "admin"})
    void rejectsNonReceiptRoles(String role) {
        assertThrows(IllegalArgumentException.class, () -> event(role, null, BigDecimal.ONE));
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.01", "12345.678"})
    void rejectsNonPositiveOrFractionalVnd(String amount) {
        assertThrows(IllegalArgumentException.class, () -> event("ADMIN", null, new BigDecimal(amount)));
    }

    @Test void doesNotInventAnAmountCap() {
        assertEquals(new BigDecimal("999999999999999999999999999999"),
                event("ADMIN", null, new BigDecimal("999999999999999999999999999999")).amount());
    }

    @Test void rejectsMissingBlankLongOrControlCharacterOverrideReasons() {
        for (String reason : new String[]{null, "", "   ", "x".repeat(1025), "secret\nforged", "secret\u007fforged"}) {
            var failure = assertThrows(IllegalArgumentException.class, () -> event("BRANCH_MANAGER", reason, BigDecimal.ONE));
            assertFalse(failure.toString().contains("secret"));
        }
        assertDoesNotThrow(() -> event("BRANCH_MANAGER", "x".repeat(1024), BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> event("ADMIN", "unrequested override", BigDecimal.ONE));
    }

    @Test void rejectsMalformedIdentifiersAndSubMicrosecondTimestamp() {
        assertThrows(IllegalArgumentException.class, () -> new PaymentReceiptAuditEvent(
                "TK-ACTOR1", "TK-OWNER1", "TT-2613-ABCDEFGH", "DT-2611-ABC123", BigDecimal.ONE, AT,
                "request-test", "ADMIN", null));
        assertThrows(IllegalArgumentException.class, () -> new PaymentReceiptAuditEvent(
                "TK-ACTOR1", "TK-OWNER1", "TT-2611-ABCDEFGH", "DT-2611-ABC123", BigDecimal.ONE, AT.plusNanos(1),
                "request-test", "ADMIN", null));
        assertThrows(IllegalArgumentException.class, () -> new PaymentReceiptAuditEvent(
                "TK-ACTOR1", "TK-OWNER1", "TT-2611-ABCDEFGH", "DT-2611-ABC123", BigDecimal.ONE, AT,
                "request\ninjected", "ADMIN", null));
    }

    @Test void hidesFreeTextFromAllTransportRepresentations() {
        var value = event("BRANCH_MANAGER", "PRIVATE-REASON-SENTINEL", BigDecimal.ONE);
        var command = new RecordPaymentReceiptAuditCommand(value);
        var api = new PaymentReceiptAudit(value.actorAccountCode(), value.subjectAccountCode(), value.receiptCode(),
                value.bookingCode(), value.amount(), value.occurredAt(), value.requestId(), value.actorRole(), value.overrideReason());
        for (Object transport : new Object[]{value, command, api}) {
            assertFalse(transport.toString().contains("PRIVATE-REASON-SENTINEL"));
            assertTrue(transport.toString().contains("REDACTED"));
        }
    }
}
