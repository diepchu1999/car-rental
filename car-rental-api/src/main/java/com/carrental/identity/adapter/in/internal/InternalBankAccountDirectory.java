package com.carrental.identity.adapter.in.internal;

import com.carrental.identity.api.BankAccountDirectory;
import com.carrental.identity.application.port.in.CheckBankAccountUseCase;
import org.springframework.stereotype.Component;

/** Cổng module chỉ đi qua use case identity (ADR-0008). */
@Component
class InternalBankAccountDirectory implements BankAccountDirectory {
    private final CheckBankAccountUseCase check;
    InternalBankAccountDirectory(CheckBankAccountUseCase check) { this.check = check; }
    @Override public boolean exists(String accountCode) { return check.exists(accountCode); }
}
