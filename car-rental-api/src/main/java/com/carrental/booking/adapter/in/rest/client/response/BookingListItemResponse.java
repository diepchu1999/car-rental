package com.carrental.booking.adapter.in.rest.client.response;

import com.carrental.booking.application.view.BookingDisplay;
import com.carrental.booking.application.view.BookingListItem;
import com.carrental.shared.api.BranchDisplayResponse;
import com.carrental.shared.api.VehicleDisplayResponse;
import com.carrental.booking.domain.BookingStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Tóm tắt đơn của khách; chỉ mã nghiệp vụ và giá đã lưu, không lộ chủ hoặc mã khóa lịch nội bộ. */
public record BookingListItemResponse(String code, String vehicleCode, String branchCode,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED) VehicleDisplayResponse vehicle,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED) BranchDisplayResponse branch,
        Instant startAt, Instant endAt, BookingStatus status, long totalAmount, long deposit,
        long balance, Instant holdExpiresAt, Instant createdAt) {
    /** BR-122/ADR-0014: ánh xạ snapshot, không định giá lại và không giả định trạng thái theo giờ hiện tại. */
    public static BookingListItemResponse fromDisplay(BookingDisplay<BookingListItem> display) {
        var item = display.booking();
        return new BookingListItemResponse(item.code(), item.vehicleCode(), item.branchCode(),
                BookingResponse.vehicleResponse(display), BookingResponse.branchResponse(display), item.startAt(),
                item.endAt(), item.status(), item.totalAmount(), item.deposit(), item.balance(),
                item.holdExpiresAt(), item.createdAt());
    }
}
