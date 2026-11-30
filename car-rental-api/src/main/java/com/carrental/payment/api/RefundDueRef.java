package com.carrental.payment.api;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundDueRef(String code, String bookingCode, BigDecimal amount, String reason,
        String sourceReceiptCode, Instant createdAt, Instant dueAt, boolean calendarIncomplete) {}
