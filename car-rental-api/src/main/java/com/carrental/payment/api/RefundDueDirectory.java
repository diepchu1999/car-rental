package com.carrental.payment.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/** Cổng nội bộ cho booking; không bind trực tiếp HTTP. Không chuyển tiền/đánh dấu đã hoàn. */
public interface RefundDueDirectory {
    /**
     * Gọi ngay sau ReceiptDirectory.record khi newlyRecorded=true, cùng transaction còn giữ khoá đơn.
     * Deposit/status lấy từ đơn đã khoá. Không gọi lại cho receipt không có refund khi replay key;
     * receipt replay đã có kết quả lần đầu, không tạo thêm tác động nghiệp vụ.
     * Ngày phát sinh là recordedAt của receipt, không lấy ngày chạy lại.
     */
    ReceiptAllocationRef allocateReceipt(String receiptCode, BigDecimal frozenDeposit, boolean bookingCancelled);

    /**
     * Gọi trong transaction đã huỷ đơn chờ; CUSTOMER_CANCELLATION hoặc HOLD_EXPIRY và mốc huỷ từ booking.
     * Cùng lần huỷ trả nghĩa vụ đã lưu; không cần CallerDirectory nên dùng được cho scheduler.
     * Booking luôn khoá/cập nhật đơn trước khi gọi payment, rồi mới gọi availability.
     */
    Optional<RefundDueRef> refundCancellation(String bookingCode, String customerAccountCode, String branchCode,
            String reason, Instant cancelledAt);
}
