package com.carrental.audit.api;

import java.time.Instant;

/** BR-214: dấu vết một lần xem tài khoản ngân hàng trong luồng hoàn tiền. */
public record BankAccountViewAudit(String actorAccountCode, String subjectAccountCode,
        String refundCode, Instant occurredAt, String requestId) { }
