package com.carrental.identity.application.service;

import com.carrental.identity.application.port.in.CheckBankAccountUseCase;
import com.carrental.identity.application.port.out.ReadBankAccountPort;
import com.carrental.shared.validation.Validations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-214: chỉ kiểm sự hiện diện, không giải mã cho luồng báo chuyển cọc. */
@Service
class BankAccountQueryService implements CheckBankAccountUseCase {
    private final ReadBankAccountPort reads;
    BankAccountQueryService(ReadBankAccountPort reads) { this.reads = reads; }
    @Override @Transactional(readOnly = true)
    public boolean exists(String accountCode) { return reads.existsByAccountCode(Validations.requiredText(accountCode, "accountCode")); }
}
