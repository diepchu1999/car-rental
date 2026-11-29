package com.carrental.audit.api;

import java.math.BigDecimal;
import java.time.Instant;

/** Dữ liệu audit tối thiểu của khoản đã hoàn, không mang thông tin ngân hàng. */
public record RefundCompletionAudit(String actorAccountCode, String subjectAccountCode, String completionCode,
        String bookingCode, BigDecimal amount, Instant completedAt, String requestId, String actorRole) { }
