package com.carrental.pricing.application.view;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/** Read model lịch lễ bất biến; bên gọi tự áp quy tắc khi thiếu coverage. */
public record HolidayCalendarDetail(LocalDate declaredThrough, Set<LocalDate> dates) {
    public HolidayCalendarDetail {
        Objects.requireNonNull(declaredThrough, "declaredThrough");
        dates = Set.copyOf(dates);
    }
}
