package com.carrental.audit.adapter.in.internal;

import com.carrental.audit.api.AuditDirectory;
import com.carrental.audit.api.PaymentReceiptAudit;
import com.carrental.audit.api.RefundCompletionAudit;
import com.carrental.audit.application.command.RecordPaymentReceiptAuditCommand;
import com.carrental.audit.application.port.in.RecordPaymentReceiptAuditUseCase;
import com.carrental.audit.application.port.in.RecordRefundCompletionAuditUseCase;
import com.carrental.audit.application.command.RecordDocumentViewCommand;
import com.carrental.audit.application.port.in.RecordDocumentViewUseCase;
import com.carrental.audit.domain.RefundCompletionAuditEvent;
import org.springframework.stereotype.Component;

/** Biên cross-module, chuyển yêu cầu thành command và đi qua proxy transaction của use case. */
@Component
class InternalAuditDirectory implements AuditDirectory {
    private final RecordDocumentViewUseCase useCase;
    private final RecordPaymentReceiptAuditUseCase payments;
    private final RecordRefundCompletionAuditUseCase refunds;

    /** Không gọi thẳng persistence, giữ đúng chiều Hexagonal. */
    InternalAuditDirectory(RecordDocumentViewUseCase useCase, RecordPaymentReceiptAuditUseCase payments,
            RecordRefundCompletionAuditUseCase refunds) {
        this.useCase = useCase;
        this.payments = payments;
        this.refunds = refunds;
    }

    @Override
    public void recordPaymentReceipt(PaymentReceiptAudit receipt) {
        java.util.Objects.requireNonNull(receipt, "receipt");
        payments.record(RecordPaymentReceiptAuditCommand.from(receipt.actorAccountCode(), receipt.subjectAccountCode(),
                receipt.receiptCode(), receipt.bookingCode(), receipt.amount(), receipt.recordedAt(),
                receipt.requestId(), receipt.actorRole(), receipt.overrideReason()));
    }

    /** Chuyển hợp đồng cross-module thành sự kiện đã kiểm trước khi giao use case ghi audit. */
    @Override
    public void recordRefundCompletion(RefundCompletionAudit completion) {
        refunds.recordRefundCompletion(new RefundCompletionAuditEvent(completion.actorAccountCode(),
                completion.subjectAccountCode(), completion.completionCode(), completion.bookingCode(),
                completion.amount(), completion.completedAt(), completion.requestId(), completion.actorRole()));
    }

    /** Ghi một event cho mỗi lần gọi, không cache hoặc gộp theo requestId. */
    @Override
    public void recordDocumentView(String actorAccountCode, String subjectAccountCode,
                                    String documentCode, String requestId) {
        useCase.record(new RecordDocumentViewCommand(actorAccountCode, subjectAccountCode, documentCode, requestId));
    }
}
