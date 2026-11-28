package com.carrental.booking.application.service;

import com.carrental.availability.api.AvailabilityDirectory;
import com.carrental.booking.application.command.RecordBookingReceiptCommand;
import com.carrental.booking.application.port.in.ExpireBookingHoldUseCase;
import com.carrental.booking.application.port.in.RecordBookingReceiptUseCase;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.application.port.out.WriteBookingPort;
import com.carrental.booking.application.view.BookingReceiptDetail;
import com.carrental.booking.domain.Booking;
import com.carrental.booking.domain.BookingStatus;
import com.carrental.branch.api.BranchDirectory;
import com.carrental.identity.api.CallerDirectory;
import com.carrental.identity.api.CallerRef;
import com.carrental.payment.api.ReceiptDirectory;
import com.carrental.payment.api.ReceiptRecording;
import com.carrental.payment.api.ReceiptRef;
import com.carrental.payment.api.RefundDueDirectory;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.validation.Validations;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-104/213/217/239: khoá đơn → ghi sổ và audit → chuyển đơn và khoá lịch. */
@Service
class BookingReceiptCommandService implements RecordBookingReceiptUseCase {
    private final CallerDirectory callers;
    private final BranchDirectory branches;
    private final ReadBookingPort reads;
    private final WriteBookingPort writes;
    private final ReceiptDirectory receipts;
    private final RefundDueDirectory refunds;
    private final AvailabilityDirectory availability;
    private final ExpireBookingHoldUseCase expiry;

    BookingReceiptCommandService(CallerDirectory callers, BranchDirectory branches, ReadBookingPort reads,
            WriteBookingPort writes, ReceiptDirectory receipts, RefundDueDirectory refunds,
            AvailabilityDirectory availability, ExpireBookingHoldUseCase expiry) {
        this.callers = callers;
        this.branches = branches;
        this.reads = reads;
        this.writes = writes;
        this.receipts = receipts;
        this.refunds = refunds;
        this.availability = availability;
        this.expiry = expiry;
    }

    @Override
    @Transactional
    public BookingReceiptDetail record(RecordBookingReceiptCommand command) {
        var caller = callers.current();
        boolean companyAccess = caller.hasRole("ACCOUNTANT") || caller.hasRole("ADMIN");
        if (!companyAccess && !caller.hasRole("BRANCH_MANAGER")) throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        Validations.required(command, "command");
        var booking = reads.loadForReceipt(command.bookingCode())
                .orElseThrow(() -> DomainException.notFound(ErrorCode.BOOKING_NOT_FOUND));
        if (!companyAccess) requireOwnBranch(caller, booking);
        var bank = booking.paymentTerms()
                .orElseThrow(() -> DomainException.ruleViolation(ErrorCode.BOOKING_INVALID_STATUS_TRANSITION));
        var result = receipts.record(new ReceiptRecording(booking.code(), booking.customerAccountCode(),
                booking.branchCode(), bank.bankCode(), bank.accountNumber(), command.amount(),
                command.bankTransactionReference(), command.overrideReason(), command.idempotencyKey(), command.requestId()));
        var receipt = result.receipt();
        if (result.newlyRecorded()) settle(booking, receipt, caller.accountCode());
        return new BookingReceiptDetail(receipt.code(), receipt.bookingCode(), receipt.amount(), receipt.recordedAt());
    }

    private void settle(Booking booking, ReceiptRef receipt, String actorAccountCode) {
        var at = receipt.recordedAt();
        boolean pending = booking.status() == BookingStatus.PENDING_PAYMENT;
        if (pending && !at.isBefore(booking.holdExpiresAt())) {
            // Job chưa dọn: chốt hết hạn và gom tiền còn phải hoàn, gồm cả khoản vừa ghi.
            if (!expiry.expirePendingInTransaction(booking, at)) {
                throw new IllegalStateException("The locked booking could not be expired.");
            }
            return;
        }
        var allocation = refunds.allocateReceipt(receipt.code(), BigDecimal.valueOf(booking.price().amounts().deposit()),
                booking.status() == BookingStatus.CANCELLED);
        if (pending && allocation.coversDeposit()) {
            var confirmed = booking.confirmDeposit(at);
            if (!writes.confirmPending(confirmed, actorAccountCode)) {
                throw new IllegalStateException("The locked booking could not be confirmed.");
            }
            availability.confirm(booking.reservationCode(), at);
        }
    }

    private void requireOwnBranch(CallerRef caller, Booking booking) {
        if (caller.branchId() == null || !branches.findById(caller.branchId())
                .map(branch -> branch.code().equals(booking.branchCode())).orElse(false)) {
            throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        }
    }
}
