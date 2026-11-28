package com.carrental.payment.application.view;

import java.math.BigDecimal;
import java.util.Optional;

/** Booking dùng coversDeposit để quyết định xác nhận; payment không sửa trạng thái đơn/lịch xe. */
public record ReceiptAllocationDetail(BigDecimal totalReceived, boolean coversDeposit, Optional<RefundDueDetail> refund) {}
