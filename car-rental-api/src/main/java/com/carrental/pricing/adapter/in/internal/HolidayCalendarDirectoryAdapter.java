package com.carrental.pricing.adapter.in.internal;

import com.carrental.pricing.api.HolidayCalendarDirectory;
import com.carrental.pricing.api.HolidayCalendarRef;
import com.carrental.pricing.application.port.in.GetHolidayCalendarUseCase;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Cổng tạm đã duyệt trong module-map §5; giữ chiều adapter → use case → nguồn lịch. */
@Component
class HolidayCalendarDirectoryAdapter implements HolidayCalendarDirectory {
    private final GetHolidayCalendarUseCase useCase;

    HolidayCalendarDirectoryAdapter(GetHolidayCalendarUseCase useCase) {
        this.useCase = useCase;
    }

    @Override
    public HolidayCalendarRef at(Instant at) {
        var calendar = useCase.get(at);
        return new HolidayCalendarRef(calendar.declaredThrough(), calendar.dates());
    }
}
