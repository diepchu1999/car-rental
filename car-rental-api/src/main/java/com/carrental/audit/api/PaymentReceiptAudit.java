package com.carrental.audit.api;

import java.math.BigDecimal;
import java.time.Instant;

/** Dữ liệu nội bộ do luồng ghi tiền đã xác thực cung cấp; không nhận trực tiếp body HTTP. */
public record PaymentReceiptAudit(String actorAccountCode, String subjectAccountCode, String receiptCode,
        String bookingCode, BigDecimal amount, Instant recordedAt, String requestId,
        String actorRole, String overrideReason) {
    @Override public String toString() { return "PaymentReceiptAudit[REDACTED]"; }
}
