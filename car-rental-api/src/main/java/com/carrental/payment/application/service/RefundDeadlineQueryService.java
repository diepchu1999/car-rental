package com.carrental.payment.application.service;

import com.carrental.payment.application.port.in.GetRefundDeadlineUseCase;
import com.carrental.payment.application.view.RefundDeadlineView;
import com.carrental.payment.domain.RefundDeadline;
import com.carrental.pricing.api.HolidayCalendarDirectory;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;

/** BR-215/218: đọc lịch đúng một lần qua pricing.api tạm; không phụ thuộc giá hay ngân hàng khách. */
@Service
class RefundDeadlineQueryService implements GetRefundDeadlineUseCase {
    private final HolidayCalendarDirectory calendars;

    RefundDeadlineQueryService(HolidayCalendarDirectory calendars) {
        this.calendars = calendars;
    }

    @Override
    public RefundDeadlineView get(Instant createdAt) {
        var calendar = calendars.at(Objects.requireNonNull(createdAt, "createdAt"));
        var deadline = RefundDeadline.calculate(createdAt, calendar.declaredThrough(), calendar.dates());
        return new RefundDeadlineView(deadline.dueAt(), deadline.calendarIncomplete());
    }
}
