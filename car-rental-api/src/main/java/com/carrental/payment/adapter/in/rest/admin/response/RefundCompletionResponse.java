package com.carrental.payment.adapter.in.rest.admin.response;

import com.carrental.payment.application.view.RefundCompletionDetail;
import java.math.BigDecimal;
import java.time.Instant;

public record RefundCompletionResponse(String code, String refundCode, BigDecimal amount, Instant completedAt, String status) {
    public static RefundCompletionResponse fromDomain(RefundCompletionDetail detail) {
        return new RefundCompletionResponse(detail.code(), detail.refundCode(), detail.amount(), detail.completedAt(), "COMPLETED");
    }
}
