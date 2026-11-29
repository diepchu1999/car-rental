package com.carrental.payment.domain;

import java.time.Instant;
import java.util.UUID;

/** Bản lưu bất biến, gồm phong bì mã hoá và ngữ cảnh của thao tác chuẩn bị. */
public record RefundDestinationSnapshot(UUID reference, String refundCode, int keyVersion, String nonce,
        String ciphertext, String actorAccountCode, Instant preparedAt) {
    @Override public String toString() { return "RefundDestinationSnapshot[REDACTED]"; }
}
