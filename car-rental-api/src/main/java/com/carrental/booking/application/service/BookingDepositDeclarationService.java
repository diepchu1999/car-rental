package com.carrental.booking.application.service;

import com.carrental.availability.api.AvailabilityDirectory;
import com.carrental.booking.application.command.DeclareDepositCommand;
import com.carrental.booking.application.port.in.DeclareDepositUseCase;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.application.port.out.WriteBookingPort;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.identity.api.BankAccountDirectory;
import com.carrental.identity.api.CallerDirectory;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.validation.Validations;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-214/238: khoá booking trước availability, ghép hai thay đổi vào cùng transaction. */
@Service
class BookingDepositDeclarationService implements DeclareDepositUseCase {
    private final CallerDirectory callers;
    private final BankAccountDirectory banks;
    private final ReadBookingPort reads;
    private final WriteBookingPort writes;
    private final AvailabilityDirectory availability;
    private final Clock clock;
    BookingDepositDeclarationService(CallerDirectory callers, BankAccountDirectory banks,
            ReadBookingPort reads, WriteBookingPort writes, AvailabilityDirectory availability, Clock clock) {
        this.callers = callers; this.banks = banks; this.reads = reads; this.writes = writes;
        this.availability = availability; this.clock = clock;
    }
    @Override @Transactional
    public BookingDetail declare(DeclareDepositCommand command) {
        var caller = callers.current();
        if (!caller.hasRole("CUSTOMER")) throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        Validations.required(command, "command");
        var booking = reads.loadOwnedForUpdate(command.code(), caller.accountCode())
                .orElseThrow(() -> DomainException.notFound(ErrorCode.BOOKING_NOT_FOUND));
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        booking.requireDepositDeclaration(at);
        if (!banks.exists(caller.accountCode())) throw DomainException.ruleViolation(ErrorCode.BANK_ACCOUNT_REQUIRED);
        var expiry = availability.extendHold(booking.reservationCode(), at,
                        booking.paymentTerms().orElseThrow().declaredHoldDuration())
                .orElseThrow(() -> DomainException.ruleViolation(ErrorCode.HOLD_EXPIRED));
        if (!writes.declareDeposit(booking.declareDeposit(at, expiry))) {
            throw new IllegalStateException("Locked booking did not accept its deposit declaration.");
        }
        return BookingDetail.fromBooking(reads.loadOwned(booking.code(), caller.accountCode()).orElseThrow());
    }
}
