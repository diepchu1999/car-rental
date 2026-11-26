package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.ReceiptIdempotency;
import com.carrental.payment.application.view.ReceiptIdempotencyClaim;

public interface WriteReceiptIdempotencyPort {
    ReceiptIdempotencyClaim claim(ReceiptIdempotency proposed);
    void replaceCode(ReceiptIdempotency claimed, String code);
}
