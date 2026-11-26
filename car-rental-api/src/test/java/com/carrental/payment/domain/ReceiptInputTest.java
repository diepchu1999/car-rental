package com.carrental.payment.domain;

import com.carrental.payment.application.command.RecordReceiptCommand;
import com.carrental.shared.error.DomainException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class ReceiptInputTest {
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.5", "123.0001"})
    void rejectsNonPositiveOrFractionalVnd(String amount) {
        assertThrows(DomainException.class, () -> input(amount, "ref", null));
    }
    @Test void acceptsWholeVndWithoutImposingLongLimit() {
        assertEquals(new BigDecimal("123456789012345678901234567890"), input("123456789012345678901234567890", "ref", null).amount());
        assertEquals(input("1", "ref", null).fingerprint(), input("1.00", "ref", null).fingerprint());
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", " ref", "ref ", "ref\nforged"})
    void rejectsMissingOrUnsafeReference(String reference) {
        assertThrows(DomainException.class, () -> input("1", reference, null));
    }
    @Test void enforcesIndexAndReasonBoundsWithoutEchoingValues() {
        for (String value : new String[]{"x".repeat(257), "secret\tref"}) {
            var failure = assertThrows(DomainException.class, () -> input("1", value, null));
            assertFalse(failure.toString().contains(value));
        }
        assertThrows(DomainException.class, () -> input("1", "ref", "x".repeat(1025)));
        assertThrows(DomainException.class, () -> input("1", "ref", "reason\rforged"));
    }
    @Test void fingerprintDistinguishesAmountReferenceReasonAndNull() {
        var original = input("10", "a:b", null).fingerprint();
        assertNotEquals(original, input("11", "a:b", null).fingerprint());
        assertNotEquals(original, input("10", "a", "b").fingerprint());
        assertNotEquals(original, input("10", "a:b", "").fingerprint());
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "key\nforged"})
    void requiresSafeNonBlankKey(String key) {
        assertThrows(DomainException.class, () -> new RecordReceiptCommand(input("1", "ref", null), key, "req-1"));
    }
    @Test void retentionIsExactly24HoursAndSensitiveObjectsAreRedacted() {
        var input = input("1", "PRIVATE-REF", "PRIVATE-REASON");
        var at = Instant.parse("2026-11-26T01:00:00Z");
        var key = ReceiptIdempotency.create("TK-ACTOR1", "PRIVATE-KEY", input, "TT-2611-ABCDEFGH", at);
        assertEquals(at.plusSeconds(86400), key.expiresAt());
        assertEquals("ReceiptInput[REDACTED]", input.toString());
        assertEquals("ReceiptIdempotency[REDACTED]", key.toString());
        assertEquals("RecordReceiptCommand[REDACTED]", new RecordReceiptCommand(input, "PRIVATE-KEY", "req").toString());
    }
    private ReceiptInput input(String amount, String reference, String reason) {
        return new ReceiptInput("DT-2611-ABC123", "TK-OWNER1", "CN-BRANCH", "LOCAL", "00000", new BigDecimal(amount), reference, reason);
    }
}
