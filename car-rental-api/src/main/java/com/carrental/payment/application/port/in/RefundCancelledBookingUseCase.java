package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.RefundCancelledBookingCommand;
import com.carrental.payment.application.view.RefundDueDetail;
import java.util.Optional;

public interface RefundCancelledBookingUseCase {
    /** Tự sinh từ sự kiện huỷ; dùng được cho scheduler, không đọc CallerDirectory. */
    Optional<RefundDueDetail> refund(RefundCancelledBookingCommand command);
}
