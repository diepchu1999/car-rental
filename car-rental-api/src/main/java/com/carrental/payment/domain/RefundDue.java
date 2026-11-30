package com.carrental.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;

/** Khoản phải hoàn bất biến, hạn/cờ lịch thiếu chụp tại sự kiện phát sinh theo BR-215. */
public record RefundDue(String code, BookingLedgerContext context, BigDecimal amount, RefundDueReason reason,
        String sourceReceiptCode, BigDecimal sourceReceiptAmount, Instant createdAt, RefundDeadline deadline) {
    public RefundDue {
        ReceiptInput.identifier(code, "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
        Objects.requireNonNull(context); Objects.requireNonNull(reason); Objects.requireNonNull(createdAt); Objects.requireNonNull(deadline);
        BookingLedgerBalance.wholeNonNegative(amount);
        if (amount.signum() == 0) throw new IllegalArgumentException("A refund obligation must be positive.");
        amount = amount.setScale(0);
        if (reason.isReceiptSource()) {
            ReceiptInput.identifier(sourceReceiptCode, "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
            BookingLedgerBalance.wholeNonNegative(sourceReceiptAmount);
            if (amount.compareTo(sourceReceiptAmount) > 0) throw new IllegalArgumentException("Refund exceeds its source receipt.");
        } else if (sourceReceiptCode != null || sourceReceiptAmount != null) {
            throw new IllegalArgumentException("Cancellation refunds have no single source receipt.");
        }
        if (createdAt.getNano() % 1000 != 0 || deadline.dueAt().getNano() % 1000 != 0
                || !deadline.dueAt().isAfter(createdAt)
                || !deadline.dueAt().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalTime().equals(LocalTime.of(23, 59, 59, 999999000))) {
            throw new IllegalArgumentException("Refund deadline must be the frozen end of a Vietnam business day.");
        }
    }
}
