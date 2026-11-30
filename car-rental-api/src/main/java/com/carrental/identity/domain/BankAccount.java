package com.carrental.identity.domain;

import com.carrental.shared.error.DomainException;
import com.carrental.shared.validation.Validations;

/** BR-214: thông tin khách tự khai để nhận tiền hoàn; không chứng nhận tài khoản tồn tại ở ngân hàng. */
public record BankAccount(String bankCode, String accountNumber, String accountHolder) {
    /** Giới hạn kỹ thuật payload, không suy độ dài/định dạng tài khoản riêng của từng ngân hàng. */
    public BankAccount {
        bankCode = text(bankCode, "bankCode");
        accountNumber = text(accountNumber, "accountNumber");
        accountHolder = text(accountHolder, "accountHolder");
    }

    /** Giữ nguyên chữ và số 0 đầu; không tự chuẩn hoá một định danh chuyển tiền. */
    private static String text(String value, String field) {
        Validations.requiredText(value, field);
        if (value.length() > 256 || value.codePoints().anyMatch(Character::isISOControl)) {
            throw DomainException.invalidInput(field + " must have at most 256 characters and no control characters.");
        }
        return value;
    }

    /** security-guideline §4: không in số, tên chủ hoặc ngân hàng khi log object. */
    @Override public String toString() { return "BankAccount[redacted]"; }
}
