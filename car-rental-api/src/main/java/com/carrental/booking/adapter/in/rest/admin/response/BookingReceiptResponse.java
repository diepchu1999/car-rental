package com.carrental.booking.adapter.in.rest.admin.response;

import com.carrental.booking.application.view.BookingReceiptDetail;
import java.math.BigDecimal;
import java.time.Instant;

public record BookingReceiptResponse(String code, String bookingCode, BigDecimal amount, Instant recordedAt) {
    public static BookingReceiptResponse fromDomain(BookingReceiptDetail detail) {
        return new BookingReceiptResponse(detail.code(), detail.bookingCode(), detail.amount(), detail.recordedAt());
    }
}
