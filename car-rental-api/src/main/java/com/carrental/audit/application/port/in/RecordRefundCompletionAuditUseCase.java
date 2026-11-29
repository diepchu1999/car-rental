package com.carrental.audit.application.port.in;

import com.carrental.audit.domain.RefundCompletionAuditEvent;

public interface RecordRefundCompletionAuditUseCase {
    void recordRefundCompletion(RefundCompletionAuditEvent event);
}
