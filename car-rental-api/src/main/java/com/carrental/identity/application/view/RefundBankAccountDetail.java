package com.carrental.identity.application.view;

import com.carrental.identity.domain.BankAccount;
import com.carrental.identity.domain.ProtectedBankAccount;

/** Cả hai biểu diễn đến từ một lần đọc, để dữ liệu thấy và dữ liệu lưu luôn đi cùng nhau. */
public record RefundBankAccountDetail(BankAccount bankAccount, ProtectedBankAccount encrypted) {
    @Override public String toString() { return "RefundBankAccountDetail[REDACTED]"; }
}
