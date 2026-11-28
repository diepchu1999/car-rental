package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.RefundDue;

public interface WriteRefundDuePort {
    boolean tryInsertCode(String code);
    void insert(RefundDue due);
}
