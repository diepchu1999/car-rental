package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.PrepareRefundDestinationCommand;
import com.carrental.payment.application.view.RefundDestinationDetail;

/** Cổng chuẩn bị thông tin chuyển hoàn của kế toán, thuộc BR-215. */
public interface PrepareRefundDestinationUseCase {
    /** Trả thông tin cần chuyển kèm tham chiếu của bản sao đã lưu. */
    RefundDestinationDetail prepare(PrepareRefundDestinationCommand command);
}
