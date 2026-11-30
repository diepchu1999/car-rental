package com.carrental.payment.adapter.out.persistence;

import com.carrental.PostgresTestConfiguration;
import com.carrental.payment.application.port.in.GetRefundDeadlineUseCase;
import com.carrental.pricing.api.HolidayCalendarDirectory;
import com.carrental.pricing.api.RentalPricingDirectory;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.rental.RentalType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** Nguồn YAML → pricing.api → use case payment → domain; kiểm lưu kết quả bằng fixture V018 thật. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "car-rental.pricing.weekend-days=MONDAY")
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional
class RefundDeadlineIntegrationTest extends PaymentLedgerDatabaseSupport {
    @Autowired GetRefundDeadlineUseCase deadlines;
    @Autowired HolidayCalendarDirectory calendars;
    @Autowired RentalPricingDirectory rentalPrices;

    /** Cuối tuần giá cố tình là MONDAY; hạn hoàn vẫn dùng thứ Hai–thứ Sáu theo BR-215. */
    @ParameterizedTest
    @CsvSource({
            "2026-11-20T03:00:00Z,2026-11-26T16:59:59.999999Z,false",
            "2026-12-31T03:00:00Z,2027-01-06T16:59:59.999999Z,false",
            "2027-12-31T03:00:00Z,2028-01-05T16:59:59.999999Z,true"})
    void realCalendarComputesStorableDeadline(String created, String expected, boolean incomplete) {
        var deadline = deadlines.get(Instant.parse(created));
        assertEquals(Instant.parse(expected), deadline.dueAt());
        assertEquals(incomplete, deadline.calendarIncomplete());
        // Chỉ fixture ghi refund_due trong phần này; luồng ghi sổ production được nối ở phần tiếp.
        long id = insertDue(due().addValue("createdAt", created)
                .addValue("dueAt", deadline.dueAt().toString()).addValue("incomplete", deadline.calendarIncomplete()));
        execute("SET CONSTRAINTS ALL IMMEDIATE");
        var values = Map.of("id", id);
        assertEquals(deadline.dueAt(), jdbc.queryForObject(sql.load("sql/payment/read_refund_deadline_for_test.sql"),
                values, (rs, row) -> rs.getTimestamp("due_at").toInstant()));
        assertEquals(incomplete, jdbc.queryForObject(sql.load("sql/payment/read_refund_deadline_for_test.sql"),
                values, (rs, row) -> rs.getBoolean("calendar_incomplete")));
    }

    @Test
    void missingCalendarIsAllowedForRefundButStillRejectedForRentalPrices() {
        var at = Instant.parse("2027-12-31T03:00:00Z");
        assertTrue(deadlines.get(at).calendarIncomplete());
        var failure = assertThrowsExactly(DomainException.class, () -> rentalPrices.prepare(RentalType.DAILY,
                at, Instant.parse("2028-01-02T03:00:00Z")));
        assertEquals(ErrorCode.HOLIDAY_CALENDAR_NOT_DECLARED, failure.errorCode());
    }

    @Test
    void calendarIsImmutableAndExposesOnlyDeclaredDatesFromRealSource() {
        var calendar = calendars.at(Instant.parse("2026-11-20T03:00:00Z"));
        assertEquals(LocalDate.parse("2027-12-31"), calendar.declaredThrough());
        assertTrue(calendar.dates().contains(LocalDate.parse("2026-11-24")));
        assertTrue(calendar.dates().contains(LocalDate.parse("2027-02-10")));
        assertThrows(UnsupportedOperationException.class, () -> calendar.dates().clear());
    }

    @Test
    void databaseRejectsDeadlineRoundedIntoNextDay() {
        rejects("23514", "chk_payment_refund_due_time", () -> insertDue(
                due().addValue("dueAt", "2026-11-26T16:59:59.999999999Z")));
    }

    @Test
    void databaseRejectsRewritingFrozenDeadline() {
        var result = deadlines.get(Instant.parse(CREATED));
        long id = insertDue(due().addValue("dueAt", result.dueAt().toString())
                .addValue("incomplete", result.calendarIncomplete()));
        execute("SET CONSTRAINTS ALL IMMEDIATE");
        rejects("23514", "chk_payment_ledger_append_only", () -> execute(
                "UPDATE payment.refund_due SET due_at = due_at + interval '1 day' WHERE id = " + id));
    }
}
