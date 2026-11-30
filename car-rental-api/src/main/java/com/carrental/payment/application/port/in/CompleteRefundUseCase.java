package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.CompleteRefundCommand;
import com.carrental.payment.application.view.RefundCompletionDetail;

/** Cổng ghi khoản đã hoàn trong sổ (BR-213/215). */
public interface CompleteRefundUseCase {
    /** Ghi đúng một bản hoàn và audit, hoặc trả kết quả lần đầu khi phát lại. */
    RefundCompletionDetail complete(CompleteRefundCommand command);
}
