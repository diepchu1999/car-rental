package com.carrental.booking.adapter.in.rest.admin.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Dữ liệu sao kê và lý do khi quản lý chi nhánh ghi thay, theo BR-217/239. */
@Schema(requiredProperties = {"amount", "bankTransactionReference"})
public record RecordBookingReceiptRequest(
        BigDecimal amount,
        String bankTransactionReference,
        @Schema(nullable = true) String overrideReason
) {
    @Override
    public String toString() { return "RecordBookingReceiptRequest[REDACTED]"; }
}
