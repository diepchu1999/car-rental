package com.carrental.payment.domain;

/** Bốn nguồn nghĩa vụ hoàn đã có trong V018, BR-215/239. */
public enum RefundDueReason {
    EXCESS_RECEIPT, CANCELLED_BOOKING_RECEIPT, CUSTOMER_CANCELLATION, HOLD_EXPIRY;

    public boolean isReceiptSource() { return this == EXCESS_RECEIPT || this == CANCELLED_BOOKING_RECEIPT; }
}
