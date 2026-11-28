package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.RefundDue;
import java.util.Optional;

public interface ReadRefundDuePort {
    Optional<RefundDue> findByCode(String code);
    Optional<RefundDue> findByReceipt(String receiptCode);
    Optional<RefundDue> findCancellation(String bookingCode);
}
