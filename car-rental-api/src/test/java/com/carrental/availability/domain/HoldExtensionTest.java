package com.carrental.availability.domain;

import com.carrental.availability.application.command.ExtendReservationHoldCommand;
import com.carrental.shared.error.DomainException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** BR-238: công thức từ mốc báo, biên micro giây và đầu vào cổng nội bộ. */
class HoldExtensionTest {
    private static final Instant NOW = Instant.parse("2030-10-01T03:00:00.123456789Z");

    @Test void usesFrozenDurationAndTruncatesOnlyAfterAddition() {
        var extension = HoldExtension.from(NOW, Duration.ofSeconds(7).plusNanos(900));
        assertEquals(Instant.parse("2030-10-01T03:00:00.123456Z"), extension.declaredAt());
        assertEquals(Instant.parse("2030-10-01T03:00:07.123457Z"), extension.holdExpiresAt());
    }
    @Test void exactTwelveHoursStartsAtDeclaration() {
        var start = Instant.parse("2030-10-01T03:00:00Z");
        assertEquals(start.plusSeconds(43200), HoldExtension.from(start, Duration.ofHours(12)).holdExpiresAt());
    }
    @Test void rejectsMissingTimesAndDuration() {
        assertThrows(DomainException.class, () -> HoldExtension.from(null, Duration.ofHours(12)));
        assertThrows(DomainException.class, () -> HoldExtension.from(NOW, null));
        assertThrows(DomainException.class, () -> new HoldExtension(NOW, null));
    }
    @ParameterizedTest @ValueSource(longs = {0, -1})
    void rejectsNonpositiveDuration(long seconds) {
        assertThrows(DomainException.class, () -> HoldExtension.from(NOW, Duration.ofSeconds(seconds)));
    }
    @Test void rejectsUnrepresentableDeadlineAndOverflow() {
        assertThrows(DomainException.class, () -> HoldExtension.from(NOW.truncatedTo(java.time.temporal.ChronoUnit.SECONDS), Duration.ofNanos(1)));
        assertThrows(DomainException.class, () -> HoldExtension.from(Instant.MAX, Duration.ofSeconds(1)));
        assertThrows(DomainException.class, () -> new HoldExtension(NOW, NOW.minusSeconds(1)));
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\t"})
    void requiresReservationCode(String code) {
        assertThrows(DomainException.class, () -> ExtendReservationHoldCommand.from(code, NOW, Duration.ofHours(12)));
    }
    @Test void commandRequiresExtension() {
        assertThrows(DomainException.class, () -> new ExtendReservationHoldCommand("KL-EXT001", null));
    }
}
