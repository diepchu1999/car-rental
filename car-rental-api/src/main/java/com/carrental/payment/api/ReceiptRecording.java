package com.carrental.payment.api;

import java.math.BigDecimal;

/** Ngữ cảnh booking đã kiểm và khoá trong transaction; tuyệt đối không bind trực tiếp HTTP body. */
public record ReceiptRecording(String bookingCode, String customerAccountCode, String branchCode,
        String companyBankCode, String companyAccountNumber, BigDecimal amount, String bankTransactionReference,
        String overrideReason, String idempotencyKey, String requestId) {
    @Override public String toString() { return "ReceiptRecording[REDACTED]"; }
}
