package com.carrental.availability.application.command;

import com.carrental.availability.domain.HoldExtension;
import com.carrental.shared.validation.Validations;
import java.time.Duration;
import java.time.Instant;

/** BR-238: chỉ bên điều phối nội bộ cấp thời điểm báo và thời lượng từ bản sao trong đơn. */
public record ExtendReservationHoldCommand(String code, HoldExtension extension) {
    public ExtendReservationHoldCommand {
        code = Validations.requiredText(code, "code");
        extension = Validations.required(extension, "extension");
    }

    /** Nhận dữ liệu thô, không nhận DTO hoặc đọc cấu hình hiện tại. */
    public static ExtendReservationHoldCommand from(String code, Instant declaredAt, Duration duration) {
        return new ExtendReservationHoldCommand(code, HoldExtension.from(declaredAt, duration));
    }
}
