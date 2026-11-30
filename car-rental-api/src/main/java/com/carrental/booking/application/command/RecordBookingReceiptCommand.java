package com.carrental.booking.application.command;

import com.carrental.shared.validation.Validations;
import java.math.BigDecimal;

/** BR-239: nhận dữ liệu đối chiếu sao kê; điều kiện thanh toán luôn lấy từ đơn. */
public record RecordBookingReceiptCommand(String bookingCode, BigDecimal amount, String bankTransactionReference,
        String overrideReason, String idempotencyKey, String requestId) {
    public RecordBookingReceiptCommand {
        bookingCode = Validations.requiredText(bookingCode, "bookingCode");
    }

    @Override
    public String toString() { return "RecordBookingReceiptCommand[REDACTED]"; }
}
