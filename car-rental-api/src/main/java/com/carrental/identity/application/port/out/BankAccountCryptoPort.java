package com.carrental.identity.application.port.out;

import com.carrental.identity.domain.BankAccount;
import com.carrental.identity.domain.ProtectedBankAccount;

/** BR-214: phong bì được ràng buộc với chủ bằng AAD, không dùng lại khoá số giấy tờ. */
public interface BankAccountCryptoPort {
    ProtectedBankAccount protect(BankAccount bankAccount, String accountCode);
    BankAccount reveal(ProtectedBankAccount bankAccount, String accountCode);
}
