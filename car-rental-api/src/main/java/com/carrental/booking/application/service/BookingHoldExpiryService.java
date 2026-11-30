package com.carrental.booking.application.service;

import com.carrental.availability.api.AvailabilityDirectory;
import com.carrental.availability.api.HoldExpiryResult;
import com.carrental.booking.application.command.ExpireBookingHoldCommand;
import com.carrental.booking.application.port.in.ExpireBookingHoldUseCase;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.application.port.out.WriteBookingPort;
import com.carrental.booking.domain.Booking;
import com.carrental.booking.domain.BookingStatus;
import com.carrental.payment.api.RefundDueDirectory;
import com.carrental.shared.validation.Validations;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BR-103/304/239: ghi đơn, khoản phải hoàn rồi lịch xe theo cùng thứ tự với khách huỷ. */
@Service
class BookingHoldExpiryService implements ExpireBookingHoldUseCase {
    private final ReadBookingPort reads;
    private final WriteBookingPort writes;
    private final RefundDueDirectory refunds;
    private final AvailabilityDirectory availability;

    /** Dùng cổng nội bộ của payment và availability để xử lý ngoài request HTTP. */
    BookingHoldExpiryService(ReadBookingPort reads, WriteBookingPort writes, RefundDueDirectory refunds,
            AvailabilityDirectory availability) {
        this.reads = reads;
        this.writes = writes;
        this.refunds = refunds;
        this.availability = availability;
    }

    /**
     * Bean riêng để lời gọi qua proxy thực sự mở REQUIRES_NEW. Chỉ bắt lỗi ở bên ngoài proxy này.
     * Chỉ bên thắng CAS được ghi khoản phải hoàn và nhả chỗ. Lỗi ở bất kỳ bước nào rollback cả dòng.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expire(ExpireBookingHoldCommand command) {
        Validations.required(command, "command");
        var found = reads.loadForExpiry(command.bookingCode());
        if (found.isEmpty()) {
            // Giữ khả năng dọn hold độc lập đã tồn tại trước module booking, qua đúng API availability.
            return availability.expireHold(command.reservationCode(), command.expiredAt()) == HoldExpiryResult.RELEASED;
        }
        var original = found.orElseThrow();
        if (!original.reservationCode().equals(command.reservationCode())) {
            throw new IllegalStateException("Booking and expiry candidate reference different reservations.");
        }
        return expirePendingInTransaction(original, command.expiredAt());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean expirePendingInTransaction(Booking original, Instant at) {
        if (original.status() != BookingStatus.PENDING_PAYMENT) return false;
        var expired = original.expire(at);
        if (expired.isEmpty()) return false;
        var cancelled = expired.orElseThrow();
        if (!writes.cancelExpiredPending(cancelled)) return false;
        refunds.refundCancellation(cancelled.code(), cancelled.customerAccountCode(), cancelled.branchCode(),
                "HOLD_EXPIRY", cancelled.statusChangedAt());
        var result = availability.expireHold(original.reservationCode(), at);
        if (result == HoldExpiryResult.NOT_ELIGIBLE) {
            throw new IllegalStateException("Expired booking reservation cannot be released.");
        }
        // ALREADY_RELEASED còn giúp khép đơn local bị job bulk cũ nhả chỗ trước khi nối booking.
        return true;
    }
}
