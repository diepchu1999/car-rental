package com.carrental.identity.adapter.in.rest.client.response;

import com.carrental.identity.application.view.BankAccountDetail;

/** Chỉ dữ liệu chủ cần kiểm lại; không trả ID số, phong bì hoặc phiên bản khoá. */
public record BankAccountResponse(String bankCode, String accountNumber, String accountHolder) {
    public static BankAccountResponse fromDomain(BankAccountDetail view) {
        return new BankAccountResponse(view.bankCode(), view.accountNumber(), view.accountHolder());
    }
    @Override public String toString() { return "BankAccountResponse[redacted]"; }
}
