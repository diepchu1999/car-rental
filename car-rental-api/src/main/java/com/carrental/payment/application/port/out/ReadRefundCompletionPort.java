package com.carrental.payment.application.port.out;

import com.carrental.payment.application.view.RefundCompletionDetail;
import java.util.Optional;

public interface ReadRefundCompletionPort {
    Optional<RefundCompletionDetail> findByRefundCode(String refundCode);
}
