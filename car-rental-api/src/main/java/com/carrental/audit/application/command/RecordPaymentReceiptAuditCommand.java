package com.carrental.audit.application.command;

import com.carrental.audit.domain.PaymentReceiptAuditEvent;
import java.math.BigDecimal;
import java.time.Instant;

/** Chỉ dữ liệu của khoản thu đã kiểm quyền; không chứa thông tin tài khoản ngân hàng. */
public record RecordPaymentReceiptAuditCommand(PaymentReceiptAuditEvent event) {
    public RecordPaymentReceiptAuditCommand { java.util.Objects.requireNonNull(event, "event"); }

    public static RecordPaymentReceiptAuditCommand from(String actor, String subject, String receipt,
            String booking, BigDecimal amount, Instant recordedAt, String requestId, String role, String reason) {
        return new RecordPaymentReceiptAuditCommand(new PaymentReceiptAuditEvent(
                actor, subject, receipt, booking, amount, recordedAt, requestId, role, reason));
    }

    @Override public String toString() { return "RecordPaymentReceiptAuditCommand[REDACTED]"; }
}
