package com.carrental.payment.application.command;

import com.carrental.shared.validation.Validations;

/** Định danh khoản phải hoàn cần lấy thông tin chuyển ở BR-215. */
public record PrepareRefundDestinationCommand(String refundCode) {
    /** Yêu cầu mã khoản có nội dung trước khi gọi use case. */
    public PrepareRefundDestinationCommand {
        refundCode = Validations.requiredText(refundCode, "refundCode");
    }
}
