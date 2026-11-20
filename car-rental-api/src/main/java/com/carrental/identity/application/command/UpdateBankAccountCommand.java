package com.carrental.identity.application.command;

import com.carrental.identity.domain.BankAccount;
import java.util.Objects;

/** BR-214: chỉ nhận thông tin ngân hàng; chủ luôn lấy từ caller, không nhận accountCode. */
public record UpdateBankAccountCommand(BankAccount bankAccount) {
    public UpdateBankAccountCommand { Objects.requireNonNull(bankAccount, "Bank account is required."); }
    public static UpdateBankAccountCommand from(String bankCode, String accountNumber, String accountHolder) {
        return new UpdateBankAccountCommand(new BankAccount(bankCode, accountNumber, accountHolder));
    }
    @Override public String toString() { return "UpdateBankAccountCommand[redacted]"; }
}
