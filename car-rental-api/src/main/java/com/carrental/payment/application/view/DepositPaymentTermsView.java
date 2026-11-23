package com.carrental.payment.application.view;

import java.time.Duration;

/** Mô hình đọc điều kiện chuyển khoản, không chứa trạng thái trả tiền hoặc ID CSDL. */
public record DepositPaymentTermsView(String bankCode, String accountNumber, String accountHolder, Duration declaredHoldDuration) {
    @Override public String toString() { return "DepositPaymentTermsView[REDACTED]"; }
}
