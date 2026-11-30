package com.carrental.payment.domain;

import java.time.Duration;
import java.time.Instant;

/** Claim khóa tới commit, không gia hạn khi phát lại; không nằm trong sổ tiền append-only. */
public record ReceiptIdempotency(String actorAccountCode, String keyHash, String requestHash,
        String receiptCode, Instant createdAt, Instant expiresAt) {
    public ReceiptIdempotency {
        ReceiptInput.identifier(actorAccountCode, "TK-[A-Z0-9]{6}");
        ReceiptInput.identifier(keyHash, "[0-9a-f]{64}");
        ReceiptInput.identifier(requestHash, "[0-9a-f]{64}");
        ReceiptInput.identifier(receiptCode, "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
        if (createdAt == null || expiresAt == null || createdAt.getNano() % 1000 != 0
                || !createdAt.plus(Duration.ofHours(24)).equals(expiresAt)) {
            throw new IllegalArgumentException("Invalid receipt idempotency window.");
        }
    }
    public static ReceiptIdempotency create(String actor, String key, ReceiptInput input, String code, Instant at) {
        return new ReceiptIdempotency(actor, ReceiptInput.digest(key), input.fingerprint(), code, at, at.plus(Duration.ofHours(24)));
    }
    @Override public String toString() { return "ReceiptIdempotency[REDACTED]"; }
}
