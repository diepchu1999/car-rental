package com.carrental.payment.adapter.in.rest.admin.response;

import com.carrental.payment.application.view.RefundDestinationDetail;
import java.math.BigDecimal;
import java.util.UUID;

/** Thông tin chuyển tay và tham chiếu phải giữ cho bước đánh dấu đã hoàn. */
public record RefundDestinationResponse(UUID destinationReference, String refundCode, BigDecimal amount,
        String bankCode, String accountNumber, String accountHolder) {
    /** Chỉ trả dữ liệu chuyển cần thiết cho người đã qua kiểm quyền, giữ bản mã nội bộ. */
    public static RefundDestinationResponse fromDomain(RefundDestinationDetail detail) {
        return new RefundDestinationResponse(detail.reference(), detail.refundCode(), detail.amount(), detail.bankCode(),
                detail.accountNumber(), detail.accountHolder());
    }

    @Override public String toString() { return "RefundDestinationResponse[REDACTED]"; }
}
