package com.carrental.payment.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record RefundCompletionKey(String actorAccountCode, String keyHash, String requestHash,
        String refundCode, Instant createdAt, Instant expiresAt) {
    public static RefundCompletionKey create(String actor, String key, String refundCode, UUID reference, Instant at) {
        return new RefundCompletionKey(actor, ReceiptInput.digest(key), ReceiptInput.digest(refundCode + "\n" + reference),
                refundCode, at, at.plus(Duration.ofHours(24)));
    }

    @Override public String toString() { return "RefundCompletionKey[REDACTED]"; }
}
