package com.carrental.payment.adapter.in.rest.admin.response;

import com.carrental.payment.application.view.RefundDestinationDetail;
import java.math.BigDecimal;
import java.util.UUID;

public record RefundDestinationResponse(UUID destinationReference, String refundCode, BigDecimal amount,
        String bankCode, String accountNumber, String accountHolder) {
    public static RefundDestinationResponse fromDomain(RefundDestinationDetail detail) {
        return new RefundDestinationResponse(detail.reference(), detail.refundCode(), detail.amount(), detail.bankCode(),
                detail.accountNumber(), detail.accountHolder());
    }

    @Override public String toString() { return "RefundDestinationResponse[REDACTED]"; }
}
