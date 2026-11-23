package com.carrental.booking.domain;

import com.carrental.payment.domain.DepositPaymentTerms;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** BR-238/240: bản sao của booking tự bảo vệ hợp đồng, không phụ thuộc payment domain. */
class BookingPaymentTermsTest {
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", " leading", "trailing ", "new\nline"})
    void rejectsInvalidBankFieldsInBothDomains(String value) {
        assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms(value, "0001", "Local", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms("Local", value, "Local", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms("Local", "0001", value, Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms(value, "0001", "Local", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms("Local", value, "Local", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms("Local", "0001", value, Duration.ofHours(12)));
    }
    @Test void rejectsOversizedFields() {
        assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms("B".repeat(65), "1", "L", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms("B", "1".repeat(129), "L", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms("B", "1", "L".repeat(257), Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms("B".repeat(65), "1", "L", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms("B", "1".repeat(129), "L", Duration.ofHours(12)));
        assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms("B", "1", "L".repeat(257), Duration.ofHours(12)));
    }
    @Test void rejectsNullZeroAndNegativeDuration() {
        for (Duration value : new Duration[] {null, Duration.ZERO, Duration.ofSeconds(-1)}) {
            assertThrows(IllegalArgumentException.class, () -> new BookingPaymentTerms("L", "1", "L", value));
            assertThrows(IllegalArgumentException.class, () -> new DepositPaymentTerms("L", "1", "L", value));
        }
    }
    @Test void preservesLeadingZerosAndFractionalDurationAndRedactsToString() {
        var terms = new BookingPaymentTerms("L", "00000123", "LOCAL COMPANY", Duration.ofNanos(1));
        assertEquals("00000123", terms.accountNumber()); assertEquals(Duration.ofNanos(1), terms.declaredHoldDuration());
        assertFalse(terms.toString().contains("00000123"));
        assertFalse(BookingTestFixtures.booking().toString().contains("0000123456"));
    }
}
