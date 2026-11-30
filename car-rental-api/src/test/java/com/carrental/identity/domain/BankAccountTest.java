package com.carrental.identity.domain;

import com.carrental.identity.application.command.UpdateBankAccountCommand;
import com.carrental.identity.application.view.BankAccountDetail;
import com.carrental.identity.adapter.in.rest.client.request.UpdateBankAccountRequest;
import com.carrental.identity.adapter.in.rest.client.response.BankAccountResponse;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class BankAccountTest {
    /** Không mất số 0 đầu, dấu tiếng Việt hoặc tự ép thành số nguyên. */
    @Test void preservesValuesAndTechnicalBoundary() {
        var account = new BankAccount("LOCAL TEST", "000123ABC", "NGUYỄN VĂN THỬ");
        assertEquals("000123ABC", account.accountNumber());
        assertEquals("NGUYỄN VĂN THỬ", account.accountHolder());
        assertDoesNotThrow(() -> new BankAccount("b".repeat(256), "0".repeat(256), "x".repeat(256)));
    }

    /** Cả ba trường đều bắt buộc; rejected value không nằm trong thông báo lỗi. */
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\t", "bad\nvalue", "bad\u0000value"})
    void rejectsMissingAndControlCharacters(String value) {
        assertInvalid(value, "000123", "LOCAL TEST");
        assertInvalid("LOCAL", value, "LOCAL TEST");
        assertInvalid("LOCAL", "000123", value);
    }
    @Test void rejectsOversizedFields() {
        assertInvalid("x".repeat(257), "000123", "LOCAL TEST");
        assertInvalid("LOCAL", "x".repeat(257), "LOCAL TEST");
        assertInvalid("LOCAL", "000123", "x".repeat(257));
    }

    /** Domain, command, view, DTO và ciphertext không tự đưa thông tin ngân hàng vào log. */
    @Test void redactsEveryObjectString() {
        var bank = new BankAccount("LOCAL", "000123ABC", "LOCAL PRIVATE HOLDER");
        var view = BankAccountDetail.from(bank);
        for (Object object : new Object[]{bank, new UpdateBankAccountCommand(bank), view,
                new UpdateBankAccountRequest(bank.bankCode(), bank.accountNumber(), bank.accountHolder()),
                BankAccountResponse.fromDomain(view), new ProtectedBankAccount(1, "PRIVATE NONCE", "PRIVATE CIPHER")}) {
            assertTrue(object.toString().endsWith("[redacted]"));
        }
    }
    private static void assertInvalid(String bank, String number, String holder) {
        var error = assertThrows(DomainException.class, () -> UpdateBankAccountCommand.from(bank, number, holder));
        assertEquals(ErrorCode.INVALID_REQUEST, error.errorCode());
        assertEquals(DomainException.Category.INVALID_INPUT, error.category());
    }
}
