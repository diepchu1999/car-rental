package com.carrental.booking.domain;

/** Trạng thái thuộc lát cắt đặt xe và xác nhận cọc (status-flow §1). */
public enum BookingStatus {
    /** Đã giữ chỗ, đang chờ trả cọc (BR-102/103/131). */
    PENDING_PAYMENT,
    /** Đã nhận đủ cọc trong hạn giữ chỗ (BR-104/239). */
    CONFIRMED,
    /** Đã huỷ do khách hoặc hết hạn (BR-103/301). */
    CANCELLED
}
