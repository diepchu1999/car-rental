package com.carrental.payment.domain;

import java.time.Instant;
import java.util.Objects;

/** Bản ghi thu bất biến; vai người ghi được lấy từ CallerDirectory, không lấy từ body. */
public record PaymentReceipt(String code, ReceiptInput input, String actorAccountCode,
        String actorRole, Instant recordedAt) {
    public PaymentReceipt {
        ReceiptInput.identifier(code, "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
        ReceiptInput.identifier(actorAccountCode, "TK-[A-Z0-9]{6}");
        Objects.requireNonNull(input); Objects.requireNonNull(recordedAt);
        if (recordedAt.getNano() % 1000 != 0) throw new IllegalArgumentException("Receipt time requires microsecond precision.");
        if ("BRANCH_MANAGER".equals(actorRole)) {
            if (input.overrideReason() == null || input.overrideReason().isBlank()) {
                throw new IllegalArgumentException("Manager receipt requires an override reason.");
            }
        } else if (!("ACCOUNTANT".equals(actorRole) || "ADMIN".equals(actorRole)) || input.overrideReason() != null) {
            throw new IllegalArgumentException("Invalid receipt actor or override metadata.");
        }
    }
    public String actingForRole() { return "BRANCH_MANAGER".equals(actorRole) ? "ACCOUNTANT" : null; }
    @Override public String toString() { return "PaymentReceipt[REDACTED]"; }
}
