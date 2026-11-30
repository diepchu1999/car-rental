package com.carrental.payment.application.port.out;

import java.time.Instant;

public interface GenerateLedgerCodePort {
    /** TT-yymm-8 theo database-guideline §2, UNIQUE ở CSDL mới quyết định mã đã tồn tại. */
    String next(Instant at);
}
