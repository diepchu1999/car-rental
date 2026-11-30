package com.carrental.payment.application.service;

import com.carrental.payment.application.command.AllocateReceiptCommand;
import com.carrental.payment.application.command.RefundCancelledBookingCommand;
import com.carrental.payment.application.port.in.*;
import com.carrental.payment.application.port.out.*;
import com.carrental.payment.application.view.ReceiptAllocationDetail;
import com.carrental.payment.application.view.RefundDueDetail;
import com.carrental.payment.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BR-215/239: nghĩa vụ tự sinh từ receipt/huỷ đơn, không cần ngân hàng khách hoặc danh tính HTTP của job. */
@Service
class RefundDueCommandService implements AllocateReceiptUseCase, RefundCancelledBookingUseCase {
    private static final int MAX_CODE_ATTEMPTS = 5;
    private final WriteBookingLedgerPort locks;
    private final ReadBookingLedgerPort balances;
    private final ReadReceiptPort receipts;
    private final ReadRefundDuePort reads;
    private final WriteRefundDuePort writes;
    private final GetRefundDeadlineUseCase deadlines;
    private final GenerateLedgerCodePort codes;

    RefundDueCommandService(WriteBookingLedgerPort locks, ReadBookingLedgerPort balances, ReadReceiptPort receipts,
            ReadRefundDuePort reads, WriteRefundDuePort writes, GetRefundDeadlineUseCase deadlines, GenerateLedgerCodePort codes) {
        this.locks = locks; this.balances = balances; this.receipts = receipts; this.reads = reads;
        this.writes = writes; this.deadlines = deadlines; this.codes = codes;
    }

    @Override @Transactional(propagation = Propagation.MANDATORY)
    public ReceiptAllocationDetail allocate(AllocateReceiptCommand command) {
        var receipt = receipts.findByCode(command.receiptCode())
                .orElseThrow(() -> new IllegalStateException("Receipt allocation requires its recorded receipt."));
        var context = BookingLedgerContext.from(receipt);
        locks.lock(context.bookingCode());
        var balance = balances.balance(context);
        var existing = reads.findByReceipt(receipt.code());
        var reason = command.bookingCancelled() ? RefundDueReason.CANCELLED_BOOKING_RECEIPT : RefundDueReason.EXCESS_RECEIPT;
        if (existing.isPresent()) {
            var due = existing.orElseThrow();
            if (!due.context().equals(context) || due.reason() != reason) {
                throw new IllegalStateException("Receipt refund cause is inconsistent.");
            }
            return new ReceiptAllocationDetail(balance.received(), !command.bookingCancelled() && balance.covers(command.frozenDeposit()),
                    Optional.of(RefundDueDetail.from(due)));
        }
        BigDecimal amount = command.bookingCancelled() ? receipt.input().amount()
                : balance.excess(command.frozenDeposit(), receipt.input().amount());
        if (amount.compareTo(balance.cancellationRefund()) > 0) {
            throw new IllegalStateException("Receipt refund would exceed available received money.");
        }
        var due = amount.signum() == 0 ? Optional.<RefundDueDetail>empty()
                : Optional.of(create(context, amount, reason, receipt.code(), receipt.input().amount(), receipt.recordedAt()));
        var after = new BookingLedgerBalance(balance.received(), balance.refundDue().add(amount));
        return new ReceiptAllocationDetail(after.received(), !command.bookingCancelled() && after.covers(command.frozenDeposit()), due);
    }

    @Override @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RefundDueDetail> refund(RefundCancelledBookingCommand command) {
        var context = command.context();
        locks.lock(context.bookingCode());
        var balance = balances.balance(context);
        var existing = reads.findCancellation(context.bookingCode());
        if (existing.isPresent()) {
            var due = existing.orElseThrow();
            if (!due.context().equals(context)) throw new IllegalStateException("Cancellation refund context is inconsistent.");
            // Khách huỷ và expiry cùng trỏ một lần huỷ: trả nguyên dòng đầu, không đổi hạn/lý do.
            return Optional.of(RefundDueDetail.from(due));
        }
        var amount = balance.cancellationRefund();
        if (amount.signum() == 0) return Optional.empty();
        return Optional.of(create(context, amount, command.reason(), null, null, command.cancelledAt()));
    }

    private RefundDueDetail create(BookingLedgerContext context, BigDecimal amount, RefundDueReason reason,
            String source, BigDecimal sourceAmount, Instant eventAt) {
        var deadline = deadlines.get(eventAt);
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            var code = codes.next(eventAt);
            if (!writes.tryInsertCode(code)) continue;
            writes.insert(new RefundDue(code, context, amount, reason, source, sourceAmount, eventAt,
                    new RefundDeadline(deadline.dueAt(), deadline.calendarIncomplete())));
            return RefundDueDetail.from(reads.findByCode(code)
                    .orElseThrow(() -> new IllegalStateException("Refund obligation could not be reloaded.")));
        }
        throw new IllegalStateException("Refund code generation exhausted its retry limit.");
    }
}
