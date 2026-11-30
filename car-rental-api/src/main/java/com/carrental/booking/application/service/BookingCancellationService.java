package com.carrental.booking.application.service;

import com.carrental.availability.api.AvailabilityDirectory;
import com.carrental.booking.application.command.CancelBookingCommand;
import com.carrental.booking.application.port.in.CancelBookingUseCase;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.application.port.out.WriteBookingPort;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.identity.api.CallerDirectory;
import com.carrental.payment.api.RefundDueDirectory;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.validation.Validations;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-301/304/239: huỷ đơn chờ, ghi khoản phải hoàn và nhả giữ chỗ trong cùng transaction. */
@Service
class BookingCancellationService implements CancelBookingUseCase {
    private final CallerDirectory callers;
    private final ReadBookingPort reads;
    private final WriteBookingPort writes;
    private final RefundDueDirectory refunds;
    private final AvailabilityDirectory availability;
    private final Clock clock;

    /** Nhận các cổng module và đồng hồ; không kiểm lại giấy tờ hoặc định giá khi huỷ. */
    BookingCancellationService(CallerDirectory callers, ReadBookingPort reads, WriteBookingPort writes,
            RefundDueDirectory refunds, AvailabilityDirectory availability, Clock clock) {
        this.callers = callers;
        this.reads = reads;
        this.writes = writes;
        this.refunds = refunds;
        this.availability = availability;
        this.clock = clock;
    }

    /**
     * Khoá đơn đúng chủ, cập nhật trạng thái, ghi nghĩa vụ hoàn tiền rồi nhả chỗ.
     * Lỗi ở bất kỳ bước nào phải rollback cả đơn, lịch sử, khoản phải hoàn và giữ chỗ.
     */
    @Override
    @Transactional
    public BookingDetail cancel(CancelBookingCommand command) {
        var caller = callers.current();
        if (!caller.hasRole("CUSTOMER")) throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        Validations.required(command, "command");
        var original = reads.loadOwnedForUpdate(command.code(), caller.accountCode())
                .orElseThrow(() -> DomainException.notFound(ErrorCode.BOOKING_NOT_FOUND));
        var cancelled = original.cancel(clock.instant().truncatedTo(ChronoUnit.MICROS));
        if (!writes.cancelPendingByCustomer(cancelled)) {
            throw DomainException.ruleViolation(ErrorCode.BOOKING_INVALID_STATUS_TRANSITION);
        }
        refunds.refundCancellation(cancelled.code(), cancelled.customerAccountCode(), cancelled.branchCode(),
                "CUSTOMER_CANCELLATION", cancelled.statusChangedAt());
        availability.release(cancelled.reservationCode());
        return BookingDetail.fromBooking(cancelled);
    }
}
