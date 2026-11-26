package com.carrental.booking.domain;

import com.carrental.booking.application.view.BookingDetail;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static com.carrental.booking.domain.BookingTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/** BR-238: khai báo một lần, hạn từ mốc báo và điều kiện đóng băng, không từ hạn cũ. */
class BookingDepositDeclarationTest {
    @Test void keepsInitialExpiryForReplayAndCurrentExpiryForReading() {
        var original = booking(); var at = CREATED.plusSeconds(90);
        var declared = original.declareDeposit(at, at.plus(Duration.ofHours(12)));
        assertEquals(original.holdExpiresAt(), declared.initialHoldExpiresAt());
        assertEquals(DepositStatus.DECLARED, BookingDetail.fromBooking(declared).depositStatus());
        assertEquals(BookingDetail.fromCreatedSnapshot(original), BookingDetail.fromCreatedSnapshot(declared));
        assertEquals(original.price(), declared.price());
        assertEquals(original.statusChangedAt(), declared.statusChangedAt());
    }
    @Test void rejectsRepeatedDeclarationEvenWithAnotherTimestamp() {
        var declared = booking().declareDeposit(CREATED, CREATED.plus(Duration.ofHours(12)));
        assertEquals(ErrorCode.DEPOSIT_ALREADY_DECLARED, assertThrows(DomainException.class,
                () -> declared.requireDepositDeclaration(CREATED.plusSeconds(1))).errorCode());
    }
    @Test void acceptsLastMicrosecondButRejectsExactExpiry() {
        var value = booking(); var at = value.holdExpiresAt().minusNanos(1000);
        assertDoesNotThrow(() -> value.declareDeposit(at, at.plus(Duration.ofHours(12))));
        assertEquals(ErrorCode.HOLD_EXPIRED, assertThrows(DomainException.class,
                () -> value.requireDepositDeclaration(value.holdExpiresAt())).errorCode());
    }
    @Test void rejectsCancelledAndLegacyBookings() {
        var value = booking();
        var legacy = new Booking(value.code(), value.customerAccountCode(), value.quoteCode(), value.vehicleCode(),
                value.branchCode(), value.reservationCode(), value.startAt(), value.endAt(), value.rentalType(),
                value.driveMode(), value.pickupMethod(), value.price(), value.rentalTerms(), value.holdExpiresAt(),
                value.status(), value.createdAt(), value.statusChangedAt(), Optional.empty(), value.initialHoldExpiresAt(), Optional.empty());
        for (var invalid : java.util.List.of(value.cancel(CREATED), legacy))
            assertEquals(ErrorCode.BOOKING_INVALID_STATUS_TRANSITION, assertThrows(DomainException.class,
                    () -> invalid.requireDepositDeclaration(CREATED)).errorCode());
    }
    @Test void rejectsWrongDeadlineAndTimeBeforeCreation() {
        assertThrows(IllegalArgumentException.class, () -> booking().declareDeposit(CREATED, CREATED.plusSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> booking().requireDepositDeclaration(CREATED.minusSeconds(1)));
    }
    @Test void cancellationAndExpiryPreserveDeclaration() {
        var declared = booking().declareDeposit(CREATED, CREATED.plus(Duration.ofHours(12)));
        assertEquals(declared.depositDeclaredAt(), declared.cancel(CREATED.plusSeconds(60)).depositDeclaredAt());
        assertTrue(declared.expire(declared.initialHoldExpiresAt()).isEmpty());
        assertEquals(declared.depositDeclaredAt(), declared.expire(declared.holdExpiresAt()).orElseThrow().depositDeclaredAt());
    }
}
