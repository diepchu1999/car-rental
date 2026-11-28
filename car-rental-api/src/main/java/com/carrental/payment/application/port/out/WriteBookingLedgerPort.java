package com.carrental.payment.application.port.out;

public interface WriteBookingLedgerPort {
    /** Tuần tự hoá cộng tiền và ghi nghĩa vụ hoàn theo đơn, giữ tới outer commit; không khoá tài nguyên lịch xe. */
    void lock(String bookingCode);
}
