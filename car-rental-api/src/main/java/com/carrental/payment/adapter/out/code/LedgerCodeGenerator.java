package com.carrental.payment.adapter.out.code;

import com.carrental.payment.application.port.out.GenerateLedgerCodePort;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Mã TT có tám ký tự ngẫu nhiên, không sử dụng ID số hoặc số thứ tự sổ tiền. */
@Component
class LedgerCodeGenerator implements GenerateLedgerCodePort {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyMM", Locale.ROOT);
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    LedgerCodeGenerator(Clock clock) { this.clock = clock; }
    @Override public String next(Instant at) {
        var value = new StringBuilder("TT-").append(MONTH.format(at.atZone(clock.getZone()))).append('-');
        for (int i = 0; i < 8; i++) value.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return value.toString();
    }
}
