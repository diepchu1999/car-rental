package com.carrental.booking.adapter.in.rest.admin.response;

import com.carrental.booking.application.view.PendingDepositListItem;
import java.time.Instant;

/**
 * Dòng hàng chờ cọc cho admin-web, chỉ công bố các trường dùng khi đối chiếu.
 *
 * @param code mã đơn
 * @param branchCode mã chi nhánh
 * @param deposit số cọc VND đã đóng băng
 * @param depositStatus {@code PENDING} hoặc {@code DECLARED}
 * @param depositDeclaredAt mốc báo chuyển, hoặc {@code null}
 * @param holdExpiresAt hạn giữ chỗ đang áp dụng
 * @param createdAt mốc tạo đơn
 */
public record PendingDepositResponse(String code, String branchCode, long deposit, String depositStatus,
        Instant depositDeclaredAt, Instant holdExpiresAt, Instant createdAt) {
    /** Ánh xạ read model sang hợp đồng JSON admin. */
    public static PendingDepositResponse fromDomain(PendingDepositListItem item) {
        return new PendingDepositResponse(item.code(), item.branchCode(), item.deposit(), item.depositStatus().name(),
                item.depositDeclaredAt(), item.holdExpiresAt(), item.createdAt());
    }
}
