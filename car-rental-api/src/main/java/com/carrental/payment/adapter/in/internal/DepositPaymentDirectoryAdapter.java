package com.carrental.payment.adapter.in.internal;

import com.carrental.payment.api.DepositPaymentDirectory;
import com.carrental.payment.api.DepositPaymentTermsRef;
import com.carrental.payment.application.port.in.GetDepositPaymentTermsUseCase;
import org.springframework.stereotype.Component;

/** Đầu vào cross-module đi qua use case, không nhảy thẳng ra adapter cấu hình. */
@Component
class DepositPaymentDirectoryAdapter implements DepositPaymentDirectory {
    private final GetDepositPaymentTermsUseCase useCase;
    DepositPaymentDirectoryAdapter(GetDepositPaymentTermsUseCase useCase) { this.useCase = useCase; }
    @Override public DepositPaymentTermsRef getTerms() {
        var value = useCase.get();
        return new DepositPaymentTermsRef(value.bankCode(), value.accountNumber(), value.accountHolder(), value.declaredHoldDuration());
    }
}
