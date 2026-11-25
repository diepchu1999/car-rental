package com.carrental.availability.domain;

import com.carrental.shared.error.DomainException;
import com.carrental.shared.validation.Validations;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** BR-238: hạn tính từ thời điểm báo và thời lượng đã đóng băng; không đọc Clock/config. */
public record HoldExtension(Instant declaredAt, Instant holdExpiresAt) {
    /** Hai mốc cùng độ chính xác PostgreSQL, không làm tròn lên qua biên hết hạn. */
    public HoldExtension {
        declaredAt = Validations.required(declaredAt, "declaredAt").truncatedTo(ChronoUnit.MICROS);
        holdExpiresAt = Validations.required(holdExpiresAt, "holdExpiresAt").truncatedTo(ChronoUnit.MICROS);
        if (!holdExpiresAt.isAfter(declaredAt)) {
            throw DomainException.invalidInput("Hold extension must end after declaration.");
        }
    }

    /** Cộng trước khi cắt phần nano giây; không lấy max với hạn cũ hay tự chọn TTL. */
    public static HoldExtension from(Instant declaredAt, Duration duration) {
        Validations.required(declaredAt, "declaredAt");
        Validations.required(duration, "duration");
        if (duration.isZero() || duration.isNegative()) {
            throw DomainException.invalidInput("Hold extension duration must be positive.");
        }
        try {
            return new HoldExtension(declaredAt, declaredAt.plus(duration));
        } catch (DateTimeException | ArithmeticException failure) {
            throw DomainException.invalidInput("Hold extension is outside the supported time range.");
        }
    }
}
