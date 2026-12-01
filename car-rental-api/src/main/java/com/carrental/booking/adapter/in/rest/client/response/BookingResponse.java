package com.carrental.booking.adapter.in.rest.client.response;

import com.carrental.booking.domain.DepositStatus;
import com.carrental.booking.application.view.BookingDisplay;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.shared.api.BranchDisplayResponse;
import com.carrental.shared.api.VehicleDisplayResponse;
import com.carrental.booking.domain.BookingStatus;
import com.carrental.shared.rental.DriveMode;
import com.carrental.shared.rental.PickupMethod;
import com.carrental.shared.rental.RentalType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Hợp đồng đơn cho khách: mã nghiệp vụ, khoản tiền và trạng thái; không lộ ID số hoặc cấu hình nội bộ. */
public record BookingResponse(
        String code,
        String quoteCode,
        String vehicleCode,
String branchCode,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED) VehicleDisplayResponse vehicle,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED) BranchDisplayResponse branch,
        Instant startAt,
        Instant endAt,
        RentalType rentalType,
        DriveMode driveMode,
        PickupMethod pickupMethod,
        List<BookingLineResponse> lines,
        long rentalAmount,
        long insuranceFee,
        long totalAmount,
        BigDecimal depositRatio,
        long deposit,
        long balance,
        BookingStatus status,
        Instant holdExpiresAt,
        Instant createdAt,
        Instant statusChangedAt,
        @Schema(nullable = true) DepositTransferResponse depositTransfer,
        DepositStatus depositStatus,
        @Schema(nullable = true) Instant depositDeclaredAt
) {
    /** Không cho bên giữ danh sách nguồn thay đổi response đã tạo. */
    public BookingResponse { lines = List.copyOf(lines); }

    /** BR-122/201: map snapshot và cọc/phần còn lại đã chốt; không trả khoản thế chấp giả. */
    public static BookingResponse fromDisplay(BookingDisplay<BookingDetail> display) {
        var detail = display.booking();
        var amounts = detail.price().amounts();
        return new BookingResponse(detail.code(), detail.quoteCode(), detail.vehicleCode(), detail.branchCode(),
                vehicleResponse(display), branchResponse(display), detail.startAt(), detail.endAt(), detail.rentalType(), detail.driveMode(), detail.pickupMethod(),
                detail.price().lines().stream().map(BookingLineResponse::fromDomain).toList(),
                amounts.rentalAmount(), amounts.insuranceFee(), amounts.totalAmount(), amounts.depositRatio(),
                amounts.deposit(), amounts.balance(), detail.status(), detail.holdExpiresAt(),
                detail.createdAt(), detail.statusChangedAt(), detail.paymentTerms().map(terms -> new DepositTransferResponse(
                        terms.bankCode(), terms.accountNumber(), terms.accountHolder(), amounts.deposit(), detail.code())).orElse(null), detail.depositStatus(), detail.depositDeclaredAt().orElse(null));
    }

    /** Ánh xạ đúng ba trường xe công khai BR-808 cho cả chi tiết và danh sách. */
    static VehicleDisplayResponse vehicleResponse(BookingDisplay<?> display) {
        var vehicle = display.vehicle();
        return vehicle == null ? null : new VehicleDisplayResponse(vehicle.code(), vehicle.make(), vehicle.model());
    }

    /** Ánh xạ đúng ba trường chi nhánh công khai BR-808 cho cả chi tiết và danh sách. */
    static BranchDisplayResponse branchResponse(BookingDisplay<?> display) {
        var branch = display.branch();
        return branch == null ? null : new BranchDisplayResponse(branch.code(), branch.name(), branch.address());
    }
}
