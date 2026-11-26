package com.carrental.payment.application.service;

import com.carrental.pricing.api.HolidayCalendarDirectory;
import com.carrental.pricing.api.HolidayCalendarRef;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** BR-215: nguồn đọc một lần theo mốc phát sinh, kết quả trước không thay khi lịch sau được cập nhật. */
class RefundDeadlineQueryServiceTest {
    @Test
    void readsOnceAtOccurrenceAndDoesNotMutatePreviousResultWhenCalendarChanges() {
        var at = Instant.parse("2026-11-20T03:00:00Z");
        var calendars = mock(HolidayCalendarDirectory.class);
        when(calendars.at(at)).thenReturn(
                new HolidayCalendarRef(LocalDate.parse("2026-11-20"), Set.of()),
                new HolidayCalendarRef(LocalDate.parse("2026-12-31"), Set.of(LocalDate.parse("2026-11-24"))));
        var service = new RefundDeadlineQueryService(calendars);
        var first = service.get(at);
        assertEquals(Instant.parse("2026-11-25T16:59:59.999999Z"), first.dueAt());
        assertTrue(first.calendarIncomplete());
        verify(calendars).at(at);
        verifyNoMoreInteractions(calendars);

        var later = service.get(at);
        assertEquals(Instant.parse("2026-11-26T16:59:59.999999Z"), later.dueAt());
        assertFalse(later.calendarIncomplete());
        assertEquals(Instant.parse("2026-11-25T16:59:59.999999Z"), first.dueAt());
        assertTrue(first.calendarIncomplete());
        verify(calendars, times(2)).at(at);
        verifyNoMoreInteractions(calendars);
    }
}
