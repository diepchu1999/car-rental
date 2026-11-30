package com.carrental.payment.domain;

import java.math.BigDecimal;

/** Tổng tiền thật và tổng nghĩa vụ hoàn, kể cả khoản đã hoàn xong; không trừ một lần nữa khi completion xuất hiện. */
public record BookingLedgerBalance(BigDecimal received, BigDecimal refundDue) {
    public BookingLedgerBalance {
        wholeNonNegative(received); wholeNonNegative(refundDue);
        received = received.setScale(0); refundDue = refundDue.setScale(0);
        if (refundDue.compareTo(received) > 0) throw new IllegalStateException("Refund obligations exceed received money.");
    }

    /** BR-239: chỉ phần vượt cọc đóng băng chưa được ghi phải hoàn; không nhận số hoàn từ HTTP. */
    public BigDecimal excess(BigDecimal frozenDeposit, BigDecimal receiptAmount) {
        wholeNonNegative(frozenDeposit); wholeNonNegative(receiptAmount);
        if (frozenDeposit.signum() == 0 || receiptAmount.signum() == 0 || receiptAmount.compareTo(received) > 0) {
            throw new IllegalArgumentException("Invalid deposit or receipt amount.");
        }
        var amount = received.subtract(frozenDeposit).subtract(refundDue).max(BigDecimal.ZERO);
        if (amount.compareTo(receiptAmount) > 0) {
            throw new IllegalStateException("An earlier receipt has an unallocated refund obligation.");
        }
        return amount;
    }

    /** BR-239: huỷ đơn chờ thì hoàn tiền đã nhận chưa thành nghĩa vụ hoàn trước đó. */
    public BigDecimal cancellationRefund() { return received.subtract(refundDue); }

    public boolean covers(BigDecimal frozenDeposit) {
        wholeNonNegative(frozenDeposit);
        if (frozenDeposit.signum() == 0) throw new IllegalArgumentException("Frozen deposit must be positive.");
        return received.subtract(refundDue).compareTo(frozenDeposit) >= 0;
    }

    static void wholeNonNegative(BigDecimal amount) {
        if (amount == null || amount.signum() < 0 || amount.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Ledger amount must be whole non-negative VND.");
        }
    }
}
