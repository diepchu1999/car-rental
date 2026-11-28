package com.carrental.booking.adapter.in.rest.admin.request;

import java.math.BigDecimal;

/** Dữ liệu sao kê và lý do khi quản lý chi nhánh ghi thay, theo BR-217/239. */
public record RecordBookingReceiptRequest(BigDecimal amount, String bankTransactionReference, String overrideReason) {
    @Override
    public String toString() { return "RecordBookingReceiptRequest[REDACTED]"; }
}
