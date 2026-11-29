package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.RefundDestinationSnapshot;

public interface WriteRefundDestinationPort {
    void insert(RefundDestinationSnapshot snapshot);
}
