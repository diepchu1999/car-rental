package com.carrental.payment.application.view;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundCompletionDetail(String code, String refundCode, BigDecimal amount, Instant completedAt) { }
