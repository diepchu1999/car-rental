package com.carrental.payment.application.command;

import com.carrental.shared.error.DomainException;
import java.math.BigDecimal;

/** Cọc/trạng thái do booking đọc từ đơn đã khoá, không từ HTTP body. */
public record AllocateReceiptCommand(String receiptCode, BigDecimal frozenDeposit, boolean bookingCancelled) {
    public AllocateReceiptCommand {
        if (receiptCode == null || !receiptCode.matches("TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}")
                || frozenDeposit == null || frozenDeposit.signum() <= 0 || frozenDeposit.stripTrailingZeros().scale() > 0) {
            throw DomainException.invalidInput("Invalid receipt allocation context.");
        }
    }
}
