package com.carrental.audit.application.port.in;

import com.carrental.audit.domain.BankAccountViewAuditEvent;

/** Cổng vào ghi một lượt xem tài khoản ngân hàng theo BR-214. */
public interface RecordBankAccountViewUseCase {
    /** Ghi sự kiện trong transaction chuẩn bị bản sao đích chuyển. */
    void recordBankAccountView(BankAccountViewAuditEvent event);
}
