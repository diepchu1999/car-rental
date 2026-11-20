package com.carrental.identity.application.view;

import com.carrental.identity.domain.BankAccount;

/** Chỉ trả thông tin rõ cho chủ tài khoản sau khi kiểm quyền tại use case. */
public record BankAccountDetail(String bankCode, String accountNumber, String accountHolder) {
    public static BankAccountDetail from(BankAccount account) {
        return new BankAccountDetail(account.bankCode(), account.accountNumber(), account.accountHolder());
    }
    @Override public String toString() { return "BankAccountDetail[redacted]"; }
}
