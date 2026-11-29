package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.RefundDestinationSnapshot;

/** Cổng lưu đúng bản mã đích đã dùng để chuẩn bị chuyển. */
public interface WriteRefundDestinationPort {
    /** Thêm một bản sao gắn khoản phải hoàn, người chuẩn bị và thời điểm. */
    void insert(RefundDestinationSnapshot snapshot);
}
