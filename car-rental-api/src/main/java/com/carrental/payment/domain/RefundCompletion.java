package com.carrental.payment.domain;

import java.time.Instant;
import java.util.UUID;

/** Đánh dấu đã hoàn một khoản với bản sao đã chuẩn bị, không nhận số tiền từ biên ngoài. */
public record RefundCompletion(String code, String refundCode, UUID destinationReference, String actorAccountCode,
        String actorRole, Instant completedAt) { }
