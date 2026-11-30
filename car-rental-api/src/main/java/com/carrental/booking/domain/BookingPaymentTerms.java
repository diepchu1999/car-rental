package com.carrental.booking.domain;

import java.time.Duration;

/** ADR-0014, BR-238/240: bản sao thuộc booking, độc lập cấu hình/payment domain về sau. */
public record BookingPaymentTerms(String bankCode, String accountNumber, String accountHolder, Duration declaredHoldDuration) {
    public BookingPaymentTerms {
        text(bankCode, 64); text(accountNumber, 128); text(accountHolder, 256);
        if (declaredHoldDuration == null || declaredHoldDuration.isZero() || declaredHoldDuration.isNegative()) {
            throw new IllegalArgumentException("Invalid frozen declared hold duration.");
        }
    }
    private static void text(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max || !value.equals(value.strip())
                || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid frozen company bank account.");
        }
    }
    @Override public String toString() { return "BookingPaymentTerms[REDACTED]"; }
}
