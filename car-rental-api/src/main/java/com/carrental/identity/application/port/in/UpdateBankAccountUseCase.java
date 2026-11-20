package com.carrental.identity.application.port.in;

import com.carrental.identity.application.command.UpdateBankAccountCommand;
import com.carrental.identity.application.view.BankAccountDetail;

/** BR-214: tạo hoặc thay thế thông tin ngân hàng của chính khách đã xác thực. */
public interface UpdateBankAccountUseCase { BankAccountDetail update(UpdateBankAccountCommand command); }
