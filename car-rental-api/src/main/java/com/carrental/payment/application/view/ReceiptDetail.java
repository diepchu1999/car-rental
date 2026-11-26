package com.carrental.payment.application.view;

import com.carrental.payment.domain.PaymentReceipt;
import java.math.BigDecimal;
import java.time.Instant;

/** Kết quả bất biến của lần ghi đầu; không trả thông tin ngân hàng hoặc lý do qua cổng này. */
public record ReceiptDetail(String code, String bookingCode, BigDecimal amount, Instant recordedAt) {
    public static ReceiptDetail from(PaymentReceipt receipt) {
        return new ReceiptDetail(receipt.code(), receipt.input().bookingCode(), receipt.input().amount(), receipt.recordedAt());
    }
}
