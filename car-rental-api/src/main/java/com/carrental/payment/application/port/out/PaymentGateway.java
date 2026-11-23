package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.DepositPaymentTerms;

/** ADR-0011: cổng thanh toán. Lấy hướng dẫn chuyển khoản không xác nhận khách đã trả tiền. */
public interface PaymentGateway {
    /** BR-238/240: điều kiện dùng khi tạo đơn mới; không dùng để tính lại đơn đã có. */
    DepositPaymentTerms depositTerms();
}
