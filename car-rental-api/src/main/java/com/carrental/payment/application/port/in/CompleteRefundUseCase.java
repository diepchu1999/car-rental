package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.CompleteRefundCommand;
import com.carrental.payment.application.view.RefundCompletionDetail;

public interface CompleteRefundUseCase {
    RefundCompletionDetail complete(CompleteRefundCommand command);
}
