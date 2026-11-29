package com.carrental.identity.application.port.in;

import com.carrental.identity.application.view.RefundBankAccountDetail;
import java.util.Optional;

public interface GetRefundBankAccountUseCase {
    Optional<RefundBankAccountDetail> findDestination(String customerAccountCode);
}
