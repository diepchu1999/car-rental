package com.carrental.payment.domain;

/** Tham chiếu logic từ booking đã khoá; không FK/SQL xuyên schema (ADR-0008). */
public record BookingLedgerContext(String bookingCode, String customerAccountCode, String branchCode) {
    public BookingLedgerContext {
        ReceiptInput.identifier(bookingCode, "DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}");
        ReceiptInput.identifier(customerAccountCode, "TK-[A-Z0-9]{6}");
        ReceiptInput.identifier(branchCode, "CN-[A-Z0-9]{6}");
    }
    public static BookingLedgerContext from(PaymentReceipt receipt) {
        var input = receipt.input();
        return new BookingLedgerContext(input.bookingCode(), input.customerAccountCode(), input.branchCode());
    }
}
