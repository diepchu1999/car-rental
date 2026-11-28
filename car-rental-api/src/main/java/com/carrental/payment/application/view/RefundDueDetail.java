package com.carrental.payment.application.view;

import com.carrental.payment.domain.RefundDue;
import java.math.BigDecimal;
import java.time.Instant;

/** Chỉ mã nghiệp vụ và giá trị đã đóng băng, không mang số tài khoản hoặc ID nội bộ. */
public record RefundDueDetail(String code, String bookingCode, BigDecimal amount, String reason,
        String sourceReceiptCode, Instant createdAt, Instant dueAt, boolean calendarIncomplete) {
    public static RefundDueDetail from(RefundDue due) {
        return new RefundDueDetail(due.code(), due.context().bookingCode(), due.amount(), due.reason().name(), due.sourceReceiptCode(),
                due.createdAt(), due.deadline().dueAt(), due.deadline().calendarIncomplete());
    }
}
