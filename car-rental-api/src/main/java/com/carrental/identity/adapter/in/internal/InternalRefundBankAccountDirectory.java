package com.carrental.identity.adapter.in.internal;

import com.carrental.identity.api.RefundBankAccountDirectory;
import com.carrental.identity.api.RefundBankAccountRef;
import com.carrental.identity.application.port.in.GetRefundBankAccountUseCase;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class InternalRefundBankAccountDirectory implements RefundBankAccountDirectory {
    private final GetRefundBankAccountUseCase get;

    InternalRefundBankAccountDirectory(GetRefundBankAccountUseCase get) {
        this.get = get;
    }

    @Override
    public Optional<RefundBankAccountRef> findDestination(String customerAccountCode) {
        return get.findDestination(customerAccountCode).map(detail -> {
            var bank = detail.bankAccount();
            var encrypted = detail.encrypted();
            return new RefundBankAccountRef(bank.bankCode(), bank.accountNumber(), bank.accountHolder(),
                    encrypted.keyVersion(), encrypted.nonceBase64(), encrypted.ciphertextBase64());
        });
    }
}
