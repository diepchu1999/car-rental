package com.carrental.payment.application.command;

import com.carrental.shared.error.DomainException;
import com.carrental.shared.validation.Validations;
import java.util.UUID;

/** Đầu vào ghi hoàn BR-213/215 đã kiểm cấu trúc, không nhận số tiền từ người gọi. */
public record CompleteRefundCommand(String refundCode, UUID destinationReference, String idempotencyKey, String requestId) {
    /** Kiểm mã khoản, tham chiếu đích, khoá phát lại và mã truy vết của máy chủ. */
    public CompleteRefundCommand {
        refundCode = Validations.requiredText(refundCode, "refundCode");
        Validations.required(destinationReference, "destinationReference");
        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.codePoints().anyMatch(Character::isISOControl)) {
            throw DomainException.invalidInput("A valid Idempotency-Key is required.");
        }
        if (requestId == null || !requestId.matches("[A-Za-z0-9-]{1,64}")) {
            throw DomainException.invalidInput("A valid requestId is required.");
        }
    }

    /** Chuyển tham chiếu UUID chuẩn từ HTTP trước khi use case đọc sổ. */
    public static CompleteRefundCommand from(String code, String reference, String key, String requestId) {
        if (reference == null || !reference.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            throw DomainException.invalidInput("A valid destinationReference is required.");
        }
        return new CompleteRefundCommand(code, UUID.fromString(reference), key, requestId);
    }

    @Override public String toString() { return "CompleteRefundCommand[REDACTED]"; }
}
