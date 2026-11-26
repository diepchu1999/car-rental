package com.carrental.payment.api;

public interface ReceiptDirectory {
    /**
     * BR-213/239: yêu cầu transaction ngoài và người gọi HTTP đã xác thực.
     * Booking cung cấp ngữ cảnh đã lưu/khoá, xử lý trạng thái và khoản hoàn trước cùng COMMIT.
     * Replay không ghi thêm receipt/audit; bên điều phối cũng không áp lại tác động nghiệp vụ.
     */
    ReceiptRecordingRef record(ReceiptRecording recording);
}
