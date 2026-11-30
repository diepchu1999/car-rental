package com.carrental.payment.adapter.in.rest.admin.response;

import com.carrental.payment.application.view.PendingRefundListItem;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Dòng hàng chờ hoàn tiền. Dữ liệu ngân hàng thuộc endpoint chuẩn bị chuyển riêng.
 *
 * @param code mã khoản phải hoàn
 * @param bookingCode mã đơn phát sinh nghĩa vụ
 * @param branchCode mã chi nhánh của đơn
 * @param amount số tiền phải hoàn tính bằng VND
 * @param reason nguyên nhân phát sinh
 * @param createdAt mốc phát sinh
 * @param dueAt hạn hoàn đã lưu
 * @param calendarIncomplete hạn được tính khi lịch lễ khai báo chưa đủ
 */
public record PendingRefundResponse(String code, String bookingCode, String branchCode, BigDecimal amount,
        String reason, Instant createdAt, Instant dueAt, boolean calendarIncomplete) {
    /** Ánh xạ dữ liệu sổ sang hợp đồng JSON admin. */
    public static PendingRefundResponse fromDomain(PendingRefundListItem item) {
        return new PendingRefundResponse(item.code(), item.bookingCode(), item.branchCode(), item.amount(),
                item.reason().name(), item.createdAt(), item.dueAt(), item.calendarIncomplete());
    }
}
