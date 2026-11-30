package com.carrental.availability.application.port.in;

import com.carrental.availability.application.command.ExtendReservationHoldCommand;
import java.time.Instant;
import java.util.Optional;

/** BR-238: gia hạn một lần, trả hạn CSDL đã lưu để bên gọi chép vào đơn trong cùng transaction. */
public interface ExtendReservationHoldUseCase {
    Optional<Instant> extend(ExtendReservationHoldCommand command);
}
