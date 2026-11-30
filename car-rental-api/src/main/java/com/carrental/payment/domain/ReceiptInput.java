package com.carrental.payment.domain;

import com.carrental.shared.error.DomainException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** BR-239/240: ngữ cảnh từ đơn đã lưu, tiền/tham chiếu do nhân viên đối chiếu sao kê nhập. */
public record ReceiptInput(String bookingCode, String customerAccountCode, String branchCode,
        String companyBankCode, String companyAccountNumber, BigDecimal amount,
        String bankTransactionReference, String overrideReason) {
    public ReceiptInput {
        identifier(bookingCode, "DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}");
        identifier(customerAccountCode, "TK-[A-Z0-9]{6}");
        identifier(branchCode, "CN-[A-Z0-9]{6}");
        text(companyBankCode, 64); text(companyAccountNumber, 128); text(bankTransactionReference, 256);
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 0) {
            throw DomainException.invalidInput("Receipt amount must be a positive whole VND value.");
        }
        amount = amount.setScale(0);
        if (overrideReason != null && (overrideReason.length() > 1024
                || overrideReason.codePoints().anyMatch(Character::isISOControl))) {
            throw DomainException.invalidInput("Invalid payment override reason.");
        }
    }

    /** Độ dài + dấu null tường minh tránh ghép hai nội dung khác nhau thành một; tiền 1 và 1.0 là một. */
    public String fingerprint() {
        var value = new StringBuilder();
        for (String field : new String[]{bookingCode, customerAccountCode, branchCode, companyBankCode,
                companyAccountNumber, amount.toPlainString(), bankTransactionReference, overrideReason}) {
            if (field == null) value.append("-1:");
            else value.append(field.length()).append(':').append(field);
        }
        return digest(value.toString());
    }

    /** Chỉ lưu dấu vân tay key/nội dung, không lưu toàn bộ request vào bảng phát lại. */
    public static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException failure) { throw new IllegalStateException("SHA-256 is unavailable.", failure); }
    }

    static void identifier(String value, String pattern) {
        if (value == null || !value.matches(pattern)) throw DomainException.invalidInput("Invalid receipt identifier.");
    }
    private static void text(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max || !value.equals(value.strip())
                || value.codePoints().anyMatch(Character::isISOControl)) {
            throw DomainException.invalidInput("Invalid receipt bank information or transaction reference.");
        }
    }
    @Override public String toString() { return "ReceiptInput[REDACTED]"; }
}
