package com.carrental.audit.api;

/** Cổng nhật ký BR-130/213/214/217 chỉ thêm sự kiện có cấu trúc. */
public interface AuditDirectory {
    /**
     * BR-213/217: gọi bên trong transaction ghi khoản thu, sau khi kiểm vai/quyền chi nhánh.
     * recordedAt là mốc máy chủ đã ghi trên khoản thu. Không gọi lại khi phát lại idempotency.
     * Lỗi audit phải thoát ra để rollback cả tiền; gọi ngoài transaction bị từ chối.
     */
    void recordPaymentReceipt(PaymentReceiptAudit receipt);

    /** BR-213/215: ghi trong transaction hoàn, thất bại thì rollback cả sổ tiền. */
    void recordRefundCompletion(RefundCompletionAudit completion);

    /** BR-214: ghi từng lượt xem cùng transaction với bản sao đích, kể cả khi trùng requestId. */
    void recordBankAccountView(BankAccountViewAudit view);

    /**
     * Ghi một lần mở view-session và commit độc lập trước khi trả về.
     * Người gọi phải kiểm quyền trước; nếu ghi thất bại, không được trả dữ liệu/URL ảnh.
     * Không coi requestId là idempotency key: mỗi lần mở phải là một event.
     */
    void recordDocumentView(String actorAccountCode, String subjectAccountCode,
                            String documentCode, String requestId);
}
