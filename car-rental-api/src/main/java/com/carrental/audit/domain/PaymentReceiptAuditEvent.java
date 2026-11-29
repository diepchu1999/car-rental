package com.carrental.audit.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** BR-213/217/239: audit một khoản thu, chỉ dữ liệu cần đối soát; lý do không xuất qua toString/log. */
public record PaymentReceiptAuditEvent(String actorAccountCode, String subjectAccountCode,
        String receiptCode, String bookingCode, BigDecimal amount, Instant occurredAt,
        String requestId, String actorRole, String overrideReason) {
    public PaymentReceiptAuditEvent {
        validateDetails(actorAccountCode, subjectAccountCode, receiptCode, bookingCode, amount, occurredAt, requestId);
        if ("BRANCH_MANAGER".equals(actorRole)) {
            if (overrideReason == null || overrideReason.isBlank() || overrideReason.length() > 1024
                    || overrideReason.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("A valid payment override reason is required.");
            }
        } else if (!("ACCOUNTANT".equals(actorRole) || "ADMIN".equals(actorRole)) || overrideReason != null) {
            throw new IllegalArgumentException("Invalid payment audit actor or override metadata.");
        }
    }

    public String action() {
        return "BRANCH_MANAGER".equals(actorRole)
                ? "PAYMENT_RECEIPT_RECORDED_ON_BEHALF" : "PAYMENT_RECEIPT_RECORDED";
    }

    /** BR-217: hệ thống tự ghi vai được thay, không nhận mã một kế toán cụ thể. */
    public String actingForRole() { return "BRANCH_MANAGER".equals(actorRole) ? "ACCOUNTANT" : null; }

    static void validateDetails(String actor, String subject, String ledgerCode, String bookingCode,
            BigDecimal amount, Instant at, String requestId) {
        require(actor, "TK-[A-Z0-9]{6}");
        require(subject, "TK-[A-Z0-9]{6}");
        require(ledgerCode, "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
        require(bookingCode, "DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}");
        require(requestId, "[A-Za-z0-9-]{1,64}");
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Audit amount must be a positive whole VND value.");
        }
        Objects.requireNonNull(at, "occurredAt");
        if (at.getNano() % 1000 != 0) {
            throw new IllegalArgumentException("Audit timestamp requires microsecond precision.");
        }
    }

    private static void require(String value, String pattern) {
        if (value == null || !value.matches(pattern)) throw new IllegalArgumentException("Invalid payment audit identifier.");
    }

    @Override public String toString() { return "PaymentReceiptAuditEvent[REDACTED]"; }
}
