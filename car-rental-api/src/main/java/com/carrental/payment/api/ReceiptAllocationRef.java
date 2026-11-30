package com.carrental.payment.api;

import java.math.BigDecimal;
import java.util.Optional;

public record ReceiptAllocationRef(BigDecimal totalReceived, boolean coversDeposit, Optional<RefundDueRef> refund) {}
