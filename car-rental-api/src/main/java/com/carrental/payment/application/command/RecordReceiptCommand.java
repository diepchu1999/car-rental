package com.carrental.payment.application.command;

import com.carrental.payment.domain.ReceiptInput;
import com.carrental.shared.error.DomainException;
import java.math.BigDecimal;
import java.util.Objects;

/** Chỉ adapter nội bộ dùng: ngữ cảnh đơn phải do booking đọc, requestId do biên HTTP cung cấp. */
public record RecordReceiptCommand(ReceiptInput input, String idempotencyKey, String requestId) {
    public RecordReceiptCommand {
        Objects.requireNonNull(input);
        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.codePoints().anyMatch(Character::isISOControl)) {
            throw DomainException.invalidInput("A valid Idempotency-Key is required.");
        }
        if (requestId == null || !requestId.matches("[A-Za-z0-9-]{1,64}")) {
            throw DomainException.invalidInput("A valid requestId is required.");
        }
    }
    public static RecordReceiptCommand from(String booking, String customer, String branch, String bank,
            String account, BigDecimal amount, String reference, String reason, String key, String requestId) {
        return new RecordReceiptCommand(new ReceiptInput(booking, customer, branch, bank, account, amount, reference, reason), key, requestId);
    }
    @Override public String toString() { return "RecordReceiptCommand[REDACTED]"; }
}
