package com.carrental.payment.domain;

import java.time.Duration;

/** BR-238/240: tài khoản nhận cọc và thời lượng giữ thêm được chụp khi tạo đơn, không phải tiền đã nhận. */
public record DepositPaymentTerms(String bankCode, String accountNumber, String accountHolder, Duration declaredHoldDuration) {
    /** Giới hạn kỹ thuật khớp sổ tiền; không suy định dạng ngân hàng hay đặt số tài khoản mặc định. */
    public DepositPaymentTerms {
        text(bankCode, 64); text(accountNumber, 128); text(accountHolder, 256);
        if (declaredHoldDuration == null || declaredHoldDuration.isNegative() || declaredHoldDuration.isZero()) {
            throw new IllegalArgumentException("Invalid declared deposit hold duration.");
        }
    }
    private static void text(String value, int max) {
        if (value == null || value.isBlank() || !value.equals(value.strip()) || value.length() > max
                || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid company bank account configuration.");
        }
    }
    /** Không vô tình đưa tài khoản vào log khi debug object. */
    @Override public String toString() { return "DepositPaymentTerms[REDACTED]"; }
}
