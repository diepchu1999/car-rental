package com.carrental.payment.application.service;

import com.carrental.payment.application.port.in.GetDepositPaymentTermsUseCase;
import com.carrental.payment.application.port.out.PaymentGateway;
import com.carrental.payment.application.view.DepositPaymentTermsView;
import org.springframework.stereotype.Service;

/** BR-240/ADR-0011: chỉ đi qua port, không phụ thuộc adapter ngân hàng cụ thể. */
@Service
class DepositPaymentTermsQueryService implements GetDepositPaymentTermsUseCase {
    private final PaymentGateway gateway;
    DepositPaymentTermsQueryService(PaymentGateway gateway) { this.gateway = gateway; }
    @Override public DepositPaymentTermsView get() {
        var terms = gateway.depositTerms();
        return new DepositPaymentTermsView(terms.bankCode(), terms.accountNumber(), terms.accountHolder(), terms.declaredHoldDuration());
    }
}
