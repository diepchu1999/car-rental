package com.carrental.availability.application.command;

import com.carrental.shared.error.DomainException;
import com.carrental.shared.validation.Validations;
import java.time.Instant;

/**
 * Yêu cầu xác nhận chỗ giữ còn hạn theo BR-103 và status-flow §2.
 *
 * <p>Chỉ định danh bằng mã khóa lịch, không phải mã đơn thuê.
 * Luồng cọc dùng mốc ghi khoản thu của máy chủ; luồng thường lấy đồng hồ tại use case.
 *
 * @param code mã khóa lịch cần thao tác
 * @param recordedAt thời điểm ghi khoản thu, hoặc null để lấy đồng hồ
 */
public record ConfirmReservationCommand(String code, Instant recordedAt) {

    public ConfirmReservationCommand(String code) {
        this(code, null);
    }

    /**
     * Kiểm mã có nội dung, giữ nguyên giá trị để không đổi định danh.
     *
     * @throws DomainException nếu mã thiếu hoặc chỉ chứa khoảng trắng
     */
    public ConfirmReservationCommand {
        code = Validations.requiredText(code, "code");
    }

    /**
     * Tạo command từ mã thô, không phụ thuộc DTO của adapter.
     *
     * @param code mã khóa lịch đầu vào
     * @return command đã kiểm tra
     * @throws DomainException nếu mã không có nội dung
     */
    public static ConfirmReservationCommand from(String code) {
        return new ConfirmReservationCommand(code);
    }
}
