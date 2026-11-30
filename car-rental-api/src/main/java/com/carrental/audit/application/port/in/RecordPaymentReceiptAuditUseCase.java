package com.carrental.audit.application.port.in;

import com.carrental.audit.application.command.RecordPaymentReceiptAuditCommand;

/** BR-213: audit phải tham gia transaction khoản thu, lỗi audit phải rollback cả khoản thu. */
public interface RecordPaymentReceiptAuditUseCase {
    void record(RecordPaymentReceiptAuditCommand command);
}
