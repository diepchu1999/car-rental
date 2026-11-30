package com.carrental.audit.application.port.in;

import com.carrental.audit.domain.RefundCompletionAuditEvent;

/** Cổng ghi audit hoàn tiền, thuộc transaction do payment mở (BR-213/215). */
public interface RecordRefundCompletionAuditUseCase {
    /** Thêm đúng một sự kiện xác nhận hoàn, lỗi ghi làm transaction bên gọi quay lui. */
    void recordRefundCompletion(RefundCompletionAuditEvent event);
}
