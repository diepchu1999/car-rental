package com.carrental.pricing.api;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/** Chỉ dữ liệu lịch BR-218, không mang giá, bảo hiểm hoặc định nghĩa cuối tuần của bảng giá. */
public record HolidayCalendarRef(LocalDate declaredThrough, Set<LocalDate> dates) {
    public HolidayCalendarRef {
        Objects.requireNonNull(declaredThrough, "declaredThrough");
        dates = Set.copyOf(dates);
        if (dates.stream().anyMatch(date -> date.isAfter(declaredThrough))) {
            throw new IllegalArgumentException("Holiday date exceeds declaredThrough.");
        }
    }
}
