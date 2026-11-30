package com.carrental.payment.application.port.out;

import com.carrental.payment.application.view.RefundCompletionDetail;
import java.util.Optional;

/** Cổng đọc kết quả hoàn bất biến phục vụ phát lại và kiểm tình trạng. */
public interface ReadRefundCompletionPort {
    /** Rỗng khi khoản phải hoàn chưa có bản ghi hoàn thành. */
    Optional<RefundCompletionDetail> findByRefundCode(String refundCode);
}
