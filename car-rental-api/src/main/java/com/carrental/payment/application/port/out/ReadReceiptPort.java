package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.PaymentReceipt;
import java.util.Optional;

public interface ReadReceiptPort {
    Optional<PaymentReceipt> findByCode(String code);
}
