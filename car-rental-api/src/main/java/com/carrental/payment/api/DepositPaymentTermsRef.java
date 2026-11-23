package com.carrental.payment.api;

import java.time.Duration;

/** Hợp đồng tối thiểu giữa payment và booking; không phụ thuộc domain hoặc Spring. */
public record DepositPaymentTermsRef(String bankCode, String accountNumber, String accountHolder, Duration declaredHoldDuration) {
    @Override public String toString() { return "DepositPaymentTermsRef[REDACTED]"; }
}
