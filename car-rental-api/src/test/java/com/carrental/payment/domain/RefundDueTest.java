package com.carrental.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import com.carrental.shared.error.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class RefundDueTest {
    private static final Instant AT = Instant.parse("2026-11-28T03:00:00Z");
    private static final BookingLedgerContext CONTEXT = new BookingLedgerContext("DT-2611-ABC123", "TK-OWNER1", "CN-BRANCH");
    private static final RefundDeadline DEADLINE = RefundDeadline.calculate(AT, LocalDate.of(2027, 12, 31), Set.of());
    @ParameterizedTest @EnumSource(RefundDueReason.class)
    void preservesEveryApprovedCauseAndFrozenDeadline(RefundDueReason reason) {
        var due = due(reason, BigDecimal.TEN, reason.isReceiptSource() ? "TT-2611-RECEIPT1" : null,
                reason.isReceiptSource() ? BigDecimal.TEN : null, DEADLINE);
        assertEquals(reason, due.reason()); assertEquals(DEADLINE, due.deadline());
    }
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.5"})
    void rejectsNonPositiveOrFractionalObligation(String amount) {
        assertThrows(IllegalArgumentException.class, () -> due(RefundDueReason.HOLD_EXPIRY, new BigDecimal(amount), null, null, DEADLINE));
    }
    @Test void receiptSourceRequiresCodeAndCannotBeExceeded() {
        assertThrows(DomainException.class, () -> due(RefundDueReason.EXCESS_RECEIPT, BigDecimal.TEN, null, BigDecimal.TEN, DEADLINE));
        assertThrows(IllegalArgumentException.class, () -> due(RefundDueReason.EXCESS_RECEIPT, BigDecimal.TEN, "TT-2611-RECEIPT1", BigDecimal.ONE, DEADLINE));
    }
    @Test void cancellationCannotPretendToHaveOneSourceReceipt() {
        assertThrows(IllegalArgumentException.class, () -> due(RefundDueReason.CUSTOMER_CANCELLATION, BigDecimal.ONE, "TT-2611-RECEIPT1", BigDecimal.TEN, DEADLINE));
    }
    @Test void deadlineMustBeAfterEventAndPreciselyEndOfVietnamDay() {
        for (var time : new Instant[]{AT, DEADLINE.dueAt().plusNanos(1), DEADLINE.dueAt().minusSeconds(1)}) {
            assertThrows(IllegalArgumentException.class, () -> due(RefundDueReason.HOLD_EXPIRY, BigDecimal.ONE, null, null, new RefundDeadline(time, false)));
        }
    }
    private RefundDue due(RefundDueReason reason, BigDecimal amount, String source, BigDecimal sourceAmount, RefundDeadline deadline) {
        return new RefundDue("TT-2611-REFUND01", CONTEXT, amount, reason, source, sourceAmount, AT, deadline);
    }
}
