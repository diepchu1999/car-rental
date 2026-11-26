package com.carrental.pricing.api;

import java.time.Instant;

/** BR-215/218: cổng lịch lễ tạm ở pricing, chuyển sang config.api khi có module config. */
public interface HolidayCalendarDirectory {
    /** Lấy một bản lịch tại mốc phát sinh; không áp cổng từ chối báo giá khi lịch thiếu. */
    HolidayCalendarRef at(Instant at);
}
