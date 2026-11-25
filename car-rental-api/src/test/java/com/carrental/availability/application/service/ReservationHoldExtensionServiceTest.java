package com.carrental.availability.application.service;

import com.carrental.availability.application.command.ExtendReservationHoldCommand;
import com.carrental.availability.application.port.out.ReadReservationPort;
import com.carrental.availability.application.port.out.WriteReservationPort;
import com.carrental.availability.domain.Reservation;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Ghi trước; chỉ đọc khi cần phân biệt thiếu mã, không nuốt lỗi lưu trữ. */
class ReservationHoldExtensionServiceTest {
    private final WriteReservationPort writes = mock(WriteReservationPort.class);
    private final ReadReservationPort reads = mock(ReadReservationPort.class);
    private final ReservationHoldExtensionService service = new ReservationHoldExtensionService(writes, reads);
    private final ExtendReservationHoldCommand command = ExtendReservationHoldCommand.from(
            "KL-EXT001", Instant.parse("2030-10-01T00:00:00Z"), Duration.ofHours(12));

    @Test void returnsDatabaseDeadlineWithoutReadingFirst() {
        var result = Optional.of(command.extension().holdExpiresAt());
        when(writes.extendHold(command.code(), command.extension())).thenReturn(result);
        assertSame(result, service.extend(command));
        verifyNoInteractions(reads);
    }
    @Test void returnsEmptyWhenExistingHoldIsIneligible() {
        when(writes.extendHold(command.code(), command.extension())).thenReturn(Optional.empty());
        when(reads.loadAggregate(command.code())).thenReturn(Optional.of(mock(Reservation.class)));
        assertTrue(service.extend(command).isEmpty());
        var order = inOrder(writes, reads);
        order.verify(writes).extendHold(command.code(), command.extension());
        order.verify(reads).loadAggregate(command.code());
    }
    @Test void reportsMissingCode() {
        when(writes.extendHold(command.code(), command.extension())).thenReturn(Optional.empty());
        when(reads.loadAggregate(command.code())).thenReturn(Optional.empty());
        assertEquals(ErrorCode.RESERVATION_NOT_FOUND, assertThrows(DomainException.class, () -> service.extend(command)).errorCode());
    }
    @Test void propagatesFailureAndRejectsNullBeforePorts() {
        assertThrows(DomainException.class, () -> service.extend(null));
        verifyNoInteractions(writes, reads);
        var failure = new IllegalStateException("Storage failure");
        when(writes.extendHold(command.code(), command.extension())).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.extend(command)));
        verifyNoInteractions(reads);
    }
}
