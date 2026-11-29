package com.carrental.identity.application.service;

import com.carrental.identity.api.CallerDirectory;
import com.carrental.identity.application.port.in.GetRefundBankAccountUseCase;
import com.carrental.identity.application.port.out.BankAccountCryptoPort;
import com.carrental.identity.application.port.out.ReadBankAccountPort;
import com.carrental.identity.application.view.RefundBankAccountDetail;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.validation.Validations;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BR-215: chỉ mở dữ liệu đích cho người được phép hoàn, trong transaction lưu bản sao. */
@Service
class RefundBankAccountQueryService implements GetRefundBankAccountUseCase {
    private final CallerDirectory callers;
    private final ReadBankAccountPort reads;
    private final BankAccountCryptoPort crypto;

    /** Nhận cổng người gọi, kho lưu bản mã và cổng giải mã thuộc identity. */
    RefundBankAccountQueryService(CallerDirectory callers, ReadBankAccountPort reads, BankAccountCryptoPort crypto) {
        this.callers = callers;
        this.reads = reads;
        this.crypto = crypto;
    }

    /** Đọc đúng một lần để phần hiển thị và bản mã lưu lúc chuẩn bị luôn là cùng một tài khoản. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RefundBankAccountDetail> findDestination(String customerAccountCode) {
        var caller = callers.current();
        if (!caller.hasRole("ACCOUNTANT") && !caller.hasRole("ADMIN")) {
            throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        }
        var owner = Validations.requiredText(customerAccountCode, "customerAccountCode");
        return reads.findByAccountCode(owner).map(encrypted -> new RefundBankAccountDetail(crypto.reveal(encrypted, owner), encrypted));
    }
}
