package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.BookingLedgerContext;
import com.carrental.payment.domain.BookingLedgerBalance;

public interface ReadBookingLedgerPort {
    /** Chỉ gọi sau lock trong transaction ghi; kiểm toàn bộ hàng cùng chủ/chi nhánh trước cộng. */
    BookingLedgerBalance balance(BookingLedgerContext context);
}
