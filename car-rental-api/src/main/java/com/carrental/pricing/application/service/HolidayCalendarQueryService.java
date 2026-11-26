package com.carrental.pricing.application.service;

import com.carrental.pricing.application.port.in.GetHolidayCalendarUseCase;
import com.carrental.pricing.application.port.out.ReadPricingPolicyPort;
import com.carrental.pricing.application.view.HolidayCalendarDetail;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;

/** Dùng cùng nguồn lịch với báo giá; BR-215 cho phép bên hoàn tiền đi qua ngày chưa khai báo. */
@Service
class HolidayCalendarQueryService implements GetHolidayCalendarUseCase {
    private final ReadPricingPolicyPort policies;

    HolidayCalendarQueryService(ReadPricingPolicyPort policies) {
        this.policies = policies;
    }

    @Override
    public HolidayCalendarDetail get(Instant at) {
        var calendar = policies.parametersAt(Objects.requireNonNull(at, "at")).holidayCalendar();
        return new HolidayCalendarDetail(calendar.declaredThrough(), calendar.dates());
    }
}
