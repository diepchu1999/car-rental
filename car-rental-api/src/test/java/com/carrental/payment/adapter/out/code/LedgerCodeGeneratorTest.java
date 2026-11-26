package com.carrental.payment.adapter.out.code;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LedgerCodeGeneratorTest {
    @Test void usesVietnamMonthAtUtcMonthBoundaryAndEightRandomCharacters() {
        var at = Instant.parse("2026-11-30T17:00:00Z");
        var codes = new LedgerCodeGenerator(Clock.fixed(at, ZoneId.of("Asia/Ho_Chi_Minh")));
        assertTrue(codes.next(at).matches("TT-2612-[A-Z0-9]{8}"));
        assertTrue(codes.next(at.minusNanos(1)).matches("TT-2611-[A-Z0-9]{8}"));
    }
}
