package com.carrental.payment.adapter.in.internal;

import com.carrental.payment.api.*;
import com.carrental.payment.application.command.AllocateReceiptCommand;
import com.carrental.payment.application.command.RefundCancelledBookingCommand;
import com.carrental.payment.application.port.in.AllocateReceiptUseCase;
import com.carrental.payment.application.port.in.RefundCancelledBookingUseCase;
import com.carrental.payment.application.view.RefundDueDetail;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class RefundDueDirectoryAdapter implements RefundDueDirectory {
    private final AllocateReceiptUseCase allocations;
    private final RefundCancelledBookingUseCase cancellations;
    RefundDueDirectoryAdapter(AllocateReceiptUseCase allocations, RefundCancelledBookingUseCase cancellations) {
        this.allocations = allocations; this.cancellations = cancellations;
    }
    @Override public ReceiptAllocationRef allocateReceipt(String receipt, BigDecimal deposit, boolean cancelled) {
        var value = allocations.allocate(new AllocateReceiptCommand(receipt, deposit, cancelled));
        return new ReceiptAllocationRef(value.totalReceived(), value.coversDeposit(), value.refund().map(RefundDueDirectoryAdapter::ref));
    }
    @Override public Optional<RefundDueRef> refundCancellation(String booking, String customer, String branch, String reason, Instant at) {
        return cancellations.refund(RefundCancelledBookingCommand.from(booking, customer, branch, reason, at))
                .map(RefundDueDirectoryAdapter::ref);
    }
    private static RefundDueRef ref(RefundDueDetail due) {
        return new RefundDueRef(due.code(), due.bookingCode(), due.amount(), due.reason(), due.sourceReceiptCode(),
                due.createdAt(), due.dueAt(), due.calendarIncomplete());
    }
}
