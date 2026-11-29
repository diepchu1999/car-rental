package com.carrental.audit.application.port.out;

import com.carrental.audit.domain.AuditEvent;
import com.carrental.audit.domain.PaymentReceiptAuditEvent;
import com.carrental.audit.domain.RefundCompletionAuditEvent;

/** Cổng persistence chỉ thêm, không nhận read view theo R4. */
public interface WriteAuditEventPort {
    /** Ghi audit khoản thu trong transaction tiền; không khử trùng bằng cách bỏ qua lỗi. */
    void insertPaymentReceipt(PaymentReceiptAuditEvent event);

    /** Chèn sự kiện hoàn thành vào sổ audit, giữ nguyên thời điểm và mã truy vết. */
    void insertRefundCompletion(RefundCompletionAuditEvent event);

    /** Thêm đúng một event trong transaction của use case; không bỏ qua lỗi ghi. */
    void insert(AuditEvent event);
}
