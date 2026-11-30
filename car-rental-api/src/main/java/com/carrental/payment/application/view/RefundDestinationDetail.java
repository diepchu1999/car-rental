package com.carrental.payment.application.view;

import java.math.BigDecimal;
import java.util.UUID;

/** Thông tin tối thiểu kế toán cần để chuyển tiền từ khoản đã kiểm quyền. */
public record RefundDestinationDetail(UUID reference, String refundCode, BigDecimal amount, String bankCode,
        String accountNumber, String accountHolder) {
    @Override public String toString() { return "RefundDestinationDetail[REDACTED]"; }
}
