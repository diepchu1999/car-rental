package com.carrental.audit.domain;

import java.time.Instant;
import java.util.Objects;

/** BR-214: sự kiện bất biến chỉ giữ mã nghiệp vụ và thông tin truy vết. */
public record BankAccountViewAuditEvent(String actorAccountCode, String subjectAccountCode,
        String refundCode, Instant occurredAt, String requestId) {
    /** Kiểm mã khoản phải hoàn và các mã truy vết, dùng thời điểm do máy chủ ghi. */
    public BankAccountViewAuditEvent {
        AuditEvent.require(actorAccountCode, "TK-[A-Z0-9]{6}");
        AuditEvent.require(subjectAccountCode, "TK-[A-Z0-9]{6}");
        AuditEvent.require(refundCode, "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
        AuditEvent.require(requestId, "[A-Za-z0-9-]{1,64}");
        Objects.requireNonNull(occurredAt, "occurredAt is required.");
    }

    /** Hành động cố định của sự kiện BR-214. */
    public String action() { return "BANK_ACCOUNT_VIEWED"; }
}
