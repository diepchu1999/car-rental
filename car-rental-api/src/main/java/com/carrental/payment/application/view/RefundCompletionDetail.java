package com.carrental.payment.application.view;

import java.math.BigDecimal;
import java.time.Instant;

/** Kết quả đọc nguyên từ sổ, dùng cả khi trả lượt đầu và khi phát lại. */
public record RefundCompletionDetail(String code, String refundCode, BigDecimal amount, Instant completedAt) { }
