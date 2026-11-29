package com.carrental.audit.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundCompletionAuditEvent(String actorAccountCode, String subjectAccountCode, String completionCode,
        String bookingCode, BigDecimal amount, Instant completedAt, String requestId, String actorRole) {
    public RefundCompletionAuditEvent {
        // Thu và hoàn cần cùng hình dạng trace, mốc, tiền và vai ACCOUNTANT/ADMIN.
        if (!"ACCOUNTANT".equals(actorRole) && !"ADMIN".equals(actorRole)) {
            throw new IllegalArgumentException("Invalid refund auditor role.");
        }
        PaymentReceiptAuditEvent.validateDetails(actorAccountCode, subjectAccountCode, completionCode,
                bookingCode, amount, completedAt, requestId);
    }
}
