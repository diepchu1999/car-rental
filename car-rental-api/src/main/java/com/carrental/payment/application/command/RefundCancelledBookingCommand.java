package com.carrental.payment.application.command;

import com.carrental.payment.domain.BookingLedgerContext;
import com.carrental.payment.domain.RefundDueReason;
import com.carrental.shared.error.DomainException;
import java.time.Instant;
import java.util.Objects;

/** Sự kiện huỷ đã được booking quyết định trong transaction; ngày phát sinh lấy từ lần huỷ đó. */
public record RefundCancelledBookingCommand(BookingLedgerContext context, RefundDueReason reason, Instant cancelledAt) {
    public RefundCancelledBookingCommand {
        Objects.requireNonNull(context);
        if (reason == null || reason.isReceiptSource() || cancelledAt == null || cancelledAt.getNano() % 1000 != 0) {
            throw DomainException.invalidInput("Invalid booking cancellation refund context.");
        }
    }
    public static RefundCancelledBookingCommand from(String booking, String customer, String branch, String reason, Instant at) {
        RefundDueReason parsed;
        try { parsed = RefundDueReason.valueOf(reason); }
        catch (RuntimeException failure) { throw DomainException.invalidInput("Invalid cancellation refund reason."); }
        return new RefundCancelledBookingCommand(new BookingLedgerContext(booking, customer, branch), parsed, at);
    }
}
