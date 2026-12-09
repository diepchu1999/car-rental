package com.carrental.pricing.adapter.in.rest.client.response;

import com.carrental.pricing.application.view.QuoteDisplay;
import com.carrental.shared.api.BranchDisplayResponse;
import com.carrental.shared.api.VehicleDisplayResponse;
import com.carrental.shared.rental.DriveMode;
import com.carrental.shared.rental.PickupMethod;
import com.carrental.shared.rental.RentalType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Hợp đồng báo giá theo BR-122/231, không trả ID số hoặc toàn bộ cấu hình/lịch lễ nội bộ. */
public record QuoteResponse(String code, String vehicleCode,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED) VehicleDisplayResponse vehicle,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED) BranchDisplayResponse branch,
        Instant startAt, Instant endAt,
        RentalType rentalType, DriveMode driveMode, PickupMethod pickupMethod, List<QuoteLineResponse> lines,
        long rentalAmount, long insuranceFee, long totalAmount, Instant expiresAt, Instant createdAt) {
    /** Chọn dữ liệu đã lưu cho client; không tính lại từ giá xe hiện tại. */
    public static QuoteResponse fromDisplay(QuoteDisplay display) {
        var detail = display.quote();
        var vehicle = display.vehicle();
        var branch = display.branch();
        return new QuoteResponse(detail.code(), detail.vehicleCode(),
                vehicle == null ? null : new VehicleDisplayResponse(vehicle.code(), vehicle.make(), vehicle.model()),
                branch == null ? null : new BranchDisplayResponse(branch.code(), branch.name(), branch.address()),
                detail.startAt(), detail.endAt(),
                detail.rentalType(), detail.driveMode(), detail.pickupMethod(),
                detail.price().lines().stream().map(QuoteLineResponse::fromDomain).toList(),
                detail.price().rentalAmount(), detail.price().insuranceFee(), detail.price().totalAmount(),
                detail.expiresAt(), detail.createdAt());
    }
}
