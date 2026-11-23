package com.carrental.payment.api;

/** Cổng BR-238/240 dành cho booking chụp điều kiện lúc tạo, không nhận định đã trả tiền. */
public interface DepositPaymentDirectory {
    DepositPaymentTermsRef getTerms();
}
