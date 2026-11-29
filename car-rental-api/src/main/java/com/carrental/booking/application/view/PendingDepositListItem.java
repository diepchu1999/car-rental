package com.carrental.booking.application.view;

import com.carrental.booking.domain.DepositStatus;
import java.time.Instant;

/**
 * Dòng đọc tối thiểu để đối chiếu cọc đã đóng băng (BR-201/213/238/239).
 *
 * @param code mã đơn dùng đối chiếu nội dung chuyển khoản
 * @param branchCode mã chi nhánh của đơn
 * @param deposit số cọc VND đã lưu lúc tạo
 * @param depositDeclaredAt mốc khách báo chuyển, hoặc {@code null} nếu chưa báo
 * @param holdExpiresAt hạn giữ chỗ đang áp dụng
 * @param createdAt mốc tạo bất biến để phân trang
 */
public record PendingDepositListItem(String code, String branchCode, long deposit, Instant depositDeclaredAt,
        Instant holdExpiresAt, Instant createdAt) {
    /** Suy trạng thái cọc từ dấu báo chuyển, vì hàng chờ chỉ gồm đơn chưa xác nhận. */
    public DepositStatus depositStatus() {
        return depositDeclaredAt == null ? DepositStatus.PENDING : DepositStatus.DECLARED;
    }
}
