package com.carrental.audit.application.service;

import com.carrental.audit.application.command.RecordPaymentReceiptAuditCommand;
import com.carrental.audit.application.port.in.RecordPaymentReceiptAuditUseCase;
import com.carrental.audit.application.port.in.RecordRefundCompletionAuditUseCase;
import com.carrental.audit.application.port.out.WriteAuditEventPort;
import com.carrental.audit.domain.RefundCompletionAuditEvent;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BR-213/ADR-0011: cùng commit hoặc rollback với tiền; không dùng transaction riêng như mở giấy tờ. */
@Service
class PaymentReceiptAuditService implements RecordPaymentReceiptAuditUseCase, RecordRefundCompletionAuditUseCase {
    private final WriteAuditEventPort writes;

    PaymentReceiptAuditService(WriteAuditEventPort writes) { this.writes = writes; }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(RecordPaymentReceiptAuditCommand command) {
        writes.insertPaymentReceipt(Objects.requireNonNull(command, "command").event());
    }

    /** BR-213/215: nhận transaction của payment để audit và bản ghi hoàn cùng commit. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordRefundCompletion(RefundCompletionAuditEvent event) {
        writes.insertRefundCompletion(Objects.requireNonNull(event, "event"));
    }
}
