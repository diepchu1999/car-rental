package com.carrental.identity.application.port.in;

import com.carrental.identity.application.view.BankAccountDetail;

/** BR-214: khách xem ngân hàng của chính mình. */
public interface GetBankAccountUseCase { BankAccountDetail get(); }
