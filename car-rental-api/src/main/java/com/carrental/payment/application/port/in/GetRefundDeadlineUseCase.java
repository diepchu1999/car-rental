package com.carrental.payment.application.port.in;

import com.carrental.payment.application.view.RefundDeadlineView;
import java.time.Instant;

/** BR-215: tính một lần tại lúc tạo khoản phải hoàn, bên ghi sổ lưu cả hạn và cờ lịch thiếu. */
public interface GetRefundDeadlineUseCase {
    RefundDeadlineView get(Instant createdAt);
}
