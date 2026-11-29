package com.carrental.payment.application.command;

import com.carrental.shared.validation.Validations;

public record PrepareRefundDestinationCommand(String refundCode) {
    public PrepareRefundDestinationCommand {
        refundCode = Validations.requiredText(refundCode, "refundCode");
    }
}
