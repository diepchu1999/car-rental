package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.PaymentReceipt;

public interface WriteReceiptPort {
    /** UNIQUE xử lý đụng mã kỹ thuật; false không làm hỏng transaction PostgreSQL. */
    boolean tryInsertCode(String code);
    void insert(PaymentReceipt receipt);
}
