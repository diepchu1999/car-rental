package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.PrepareRefundDestinationCommand;
import com.carrental.payment.application.view.RefundDestinationDetail;

public interface PrepareRefundDestinationUseCase {
    RefundDestinationDetail prepare(PrepareRefundDestinationCommand command);
}
