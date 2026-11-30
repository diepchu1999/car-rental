package com.carrental.payment.application.port.in;

import com.carrental.payment.application.view.DepositPaymentTermsView;

/** BR-240: đọc điều kiện cho lần tạo đơn; không phải endpoint cấu hình công khai. */
public interface GetDepositPaymentTermsUseCase {
    DepositPaymentTermsView get();
}
