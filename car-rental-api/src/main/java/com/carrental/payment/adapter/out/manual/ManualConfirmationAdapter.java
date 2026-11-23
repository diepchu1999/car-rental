package com.carrental.payment.adapter.out.manual;

import com.carrental.payment.application.port.out.PaymentGateway;
import com.carrental.payment.domain.DepositPaymentTerms;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** ADR-0011: chuyển khoản do người đối chiếu; không gọi ngân hàng hoặc tự tạo khoản thu khi lấy hướng dẫn. */
@Component
class ManualConfirmationAdapter implements PaymentGateway {
    private final DepositPaymentTerms terms;

    /** Thiếu/rỗng cấu hình phải lỗi lúc startup; không có tài khoản nhận tiền giả dự phòng. */
    ManualConfirmationAdapter(
            @Value("${car-rental.payment.company-bank.bank-code}") String bank,
            @Value("${car-rental.payment.company-bank.account-number}") String account,
            @Value("${car-rental.payment.company-bank.account-holder}") String holder,
            @Value("${car-rental.payment.declared-hold-duration}") String duration) {
        terms = new DepositPaymentTerms(bank, account, holder, parseDuration(duration));
    }
    @Override public DepositPaymentTerms depositTerms() { return terms; }

    private static Duration parseDuration(String value) {
        try { return Duration.parse(value); }
        catch (RuntimeException failure) {
            throw new IllegalArgumentException("Invalid car-rental.payment.declared-hold-duration.");
        }
    }
}
