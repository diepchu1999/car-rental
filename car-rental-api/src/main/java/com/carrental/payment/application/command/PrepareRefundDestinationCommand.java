package com.carrental.payment.application.command;

import com.carrental.shared.validation.Validations;

/** Mã khoản phải hoàn và mã truy vết cho lượt xem theo BR-214/215. */
public record PrepareRefundDestinationCommand(String refundCode, String requestId) {
    /** Kiểm mã khoản và mã truy vết trước khi chuẩn bị đích chuyển. */
    public PrepareRefundDestinationCommand {
        refundCode = Validations.requiredText(refundCode, "refundCode");
        requestId = Validations.requiredText(requestId, "requestId");
    }
}
