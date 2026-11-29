package com.carrental.payment.adapter.in.rest.admin.response;

import com.carrental.payment.application.view.RefundCompletionDetail;
import java.math.BigDecimal;
import java.time.Instant;

/** Kết quả công khai của một khoản đã hoàn, giống nhau khi phát lại key. */
public record RefundCompletionResponse(String code, String refundCode, BigDecimal amount, Instant completedAt, String status) {
    /** Chuyển dữ liệu sổ sang DTO đã hoàn, không mở thông tin tài khoản. */
    public static RefundCompletionResponse fromDomain(RefundCompletionDetail detail) {
        return new RefundCompletionResponse(detail.code(), detail.refundCode(), detail.amount(), detail.completedAt(), "COMPLETED");
    }
}
