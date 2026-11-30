package com.carrental.pricing.application.port.in;

import com.carrental.pricing.application.view.HolidayCalendarDetail;
import java.time.Instant;

/** Đọc lịch lễ cho module khác qua internal adapter, không thực hiện báo giá. */
public interface GetHolidayCalendarUseCase {
    HolidayCalendarDetail get(Instant at);
}
