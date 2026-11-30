package com.carrental.availability.application.service;

import com.carrental.availability.application.command.ExtendReservationHoldCommand;
import com.carrental.availability.application.port.in.ExtendReservationHoldUseCase;
import com.carrental.availability.application.port.out.ReadReservationPort;
import com.carrental.availability.application.port.out.WriteReservationPort;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.validation.Validations;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-238: ghi có điều kiện nguyên tử; không đọc trước rồi quyết định còn hạn. */
@Service
class ReservationHoldExtensionService implements ExtendReservationHoldUseCase {
    private final WriteReservationPort writes;
    private final ReadReservationPort reads;

    ReservationHoldExtensionService(WriteReservationPort writes, ReadReservationPort reads) {
        this.writes = writes;
        this.reads = reads;
    }

    /** REQUIRED: rollback bên điều phối phải hoàn tác cả hạn và dấu đã gia hạn. */
    @Override
    @Transactional
    public Optional<Instant> extend(ExtendReservationHoldCommand command) {
        var checked = Validations.required(command, "command");
        var deadline = writes.extendHold(checked.code(), checked.extension());
        if (deadline.isPresent()) return deadline;
        if (reads.loadAggregate(checked.code()).isEmpty()) {
            throw DomainException.notFound(ErrorCode.RESERVATION_NOT_FOUND);
        }
        return Optional.empty();
    }
}
