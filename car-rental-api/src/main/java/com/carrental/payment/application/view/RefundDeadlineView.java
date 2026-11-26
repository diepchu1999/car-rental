package com.carrental.payment.application.view;

import java.time.Instant;

/** Hai giá trị cần lưu trên refund_due, không mang toàn bộ lịch vào sổ tiền. */
public record RefundDeadlineView(Instant dueAt, boolean calendarIncomplete) {}
