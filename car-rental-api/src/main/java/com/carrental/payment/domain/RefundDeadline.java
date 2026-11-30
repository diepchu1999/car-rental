package com.carrental.payment.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Set;

/** BR-215: kết quả đóng băng vào refund_due; không lưu cả lịch và không tính lại khi đọc sổ. */
public record RefundDeadline(Instant dueAt, boolean calendarIncomplete) {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int BUSINESS_DAYS = 3; // BR-215: ba ngày làm việc, không tính ngày phát sinh.

    public RefundDeadline {
        Objects.requireNonNull(dueAt, "dueAt");
    }

    /** BR-215: thứ Hai–thứ Sáu trừ lễ; ngày chưa khai báo không bị suy đoán là ngày lễ. */
    public static RefundDeadline calculate(Instant createdAt, LocalDate declaredThrough, Set<LocalDate> holidays) {
        var date = Objects.requireNonNull(createdAt, "createdAt").atZone(VIETNAM).toLocalDate();
        Objects.requireNonNull(declaredThrough, "declaredThrough");
        var dates = Set.copyOf(holidays);
        if (dates.stream().anyMatch(day -> day.isAfter(declaredThrough))) {
            throw new IllegalArgumentException("Holiday date exceeds declaredThrough.");
        }
        int counted = 0;
        boolean incomplete = false;
        while (counted < BUSINESS_DAYS) {
            date = date.plusDays(1);
            incomplete |= date.isAfter(declaredThrough);
            boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY
                    || date.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (!weekend && !dates.contains(date)) counted++;
        }
        // PostgreSQL TIMESTAMPTZ giữ micro giây: không dùng LocalTime.MAX (nano) rồi làm tròn sang ngày sau.
        var dueAt = date.plusDays(1).atStartOfDay(VIETNAM).toInstant().minus(1, ChronoUnit.MICROS);
        return new RefundDeadline(dueAt, incomplete);
    }
}
