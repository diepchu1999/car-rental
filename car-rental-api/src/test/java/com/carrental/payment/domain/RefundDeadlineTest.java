package com.carrental.payment.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/** BR-215: kỳ hạn theo ngày lịch VN, không phải 72 giờ hoặc lịch tăng giá cuối tuần. */
class RefundDeadlineTest {
    private static final LocalDate COVERED = LocalDate.parse("2030-12-31");

    @ParameterizedTest
    @CsvSource({
            "2026-11-16,2026-11-19", "2026-11-17,2026-11-20", "2026-11-18,2026-11-23",
            "2026-11-19,2026-11-24", "2026-11-20,2026-11-25", "2026-11-21,2026-11-25",
            "2026-11-22,2026-11-25"})
    void excludesOriginAndCountsThreeWeekdays(String origin, String expected) {
        var result = RefundDeadline.calculate(Instant.parse(origin + "T03:00:00Z"), COVERED, Set.of());
        assertEquals(Instant.parse(expected + "T16:59:59.999999Z"), result.dueAt());
        assertFalse(result.calendarIncomplete());
    }

    @Test
    void skipsConsecutiveHolidaysWithoutCountingWeekendTwice() {
        var holidays = Set.of(LocalDate.parse("2026-11-21"), LocalDate.parse("2026-11-23"),
                LocalDate.parse("2026-11-24"));
        var result = RefundDeadline.calculate(Instant.parse("2026-11-20T03:00:00Z"), COVERED, holidays);
        assertEquals(Instant.parse("2026-11-27T16:59:59.999999Z"), result.dueAt());
        assertFalse(result.calendarIncomplete());
    }

    @ParameterizedTest
    @CsvSource({
            "2026-11-22T16:59:59.999999Z,2026-11-25",
            "2026-11-22T17:00:00Z,2026-11-26"})
    void originDateUsesVietnamMidnight(String origin, String expected) {
        assertEquals(Instant.parse(expected + "T16:59:59.999999Z"),
                RefundDeadline.calculate(Instant.parse(origin), COVERED, Set.of()).dueAt());
    }

    @Test
    void crossesYearAndDeclaredNewYearHoliday() {
        var result = RefundDeadline.calculate(Instant.parse("2026-12-30T03:00:00Z"), COVERED,
                Set.of(LocalDate.parse("2027-01-01")));
        assertEquals(Instant.parse("2027-01-05T16:59:59.999999Z"), result.dueAt());
    }

    @Test
    void countsLeapDayAsAnOrdinaryWeekday() {
        assertEquals(Instant.parse("2028-03-01T16:59:59.999999Z"),
                RefundDeadline.calculate(Instant.parse("2028-02-25T03:00:00Z"), COVERED, Set.of()).dueAt());
    }

    @ParameterizedTest
    @CsvSource({"2026-11-25,false", "2026-11-24,true", "2026-11-19,true"})
    void missingCoverageNeverBlocksAndKeepsWeekendExclusion(String through, boolean incomplete) {
        var result = RefundDeadline.calculate(Instant.parse("2026-11-20T03:00:00Z"),
                LocalDate.parse(through), Set.of());
        assertEquals(Instant.parse("2026-11-25T16:59:59.999999Z"), result.dueAt());
        assertEquals(incomplete, result.calendarIncomplete());
    }

    @Test
    void stillHonorsKnownHolidaysWhenCoverageRunsOut() {
        var result = RefundDeadline.calculate(Instant.parse("2026-11-20T03:00:00Z"),
                LocalDate.parse("2026-11-23"), Set.of(LocalDate.parse("2026-11-23")));
        assertEquals(Instant.parse("2026-11-26T16:59:59.999999Z"), result.dueAt());
        assertTrue(result.calendarIncomplete());
    }

    @Test
    void rejectsContradictoryCalendarRatherThanSilentlyIgnoringIt() {
        assertThrowsExactly(IllegalArgumentException.class, () -> RefundDeadline.calculate(
                Instant.parse("2026-11-20T03:00:00Z"), LocalDate.parse("2026-11-23"),
                Set.of(LocalDate.parse("2026-11-24"))));
    }
}
