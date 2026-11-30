package com.carrental.booking.application.port.in;

import com.carrental.booking.application.command.ExpireBookingHoldCommand;
import com.carrental.booking.domain.Booking;
import java.time.Instant;

/** BR-103/304: một transaction riêng cho mỗi dòng, gồm đơn, lịch sử và nhả chỗ. */
public interface ExpireBookingHoldUseCase {
    /** True khi vừa huỷ đơn hoặc nhả hold độc lập; lỗi phải rollback toàn bộ dòng đó. */
    boolean expire(ExpireBookingHoldCommand command);

    /** BR-239: chốt hết hạn của đơn đã khoá trong chính transaction ghi khoản thu. */
    boolean expirePendingInTransaction(Booking booking, Instant at);
}
