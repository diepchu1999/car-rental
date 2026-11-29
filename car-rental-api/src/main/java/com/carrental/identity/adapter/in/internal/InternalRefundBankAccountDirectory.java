package com.carrental.identity.adapter.in.internal;

import com.carrental.identity.api.RefundBankAccountDirectory;
import com.carrental.identity.api.RefundBankAccountRef;
import com.carrental.identity.application.port.in.GetRefundBankAccountUseCase;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Adapter nội bộ dùng use case identity để trả bản mã kèm chứng từ hiển thị cho payment. */
@Component
class InternalRefundBankAccountDirectory implements RefundBankAccountDirectory {
    private final GetRefundBankAccountUseCase get;

    /** Nhận use case chịu trách nhiệm kiểm quyền trước khi mở dữ liệu đích. */
    InternalRefundBankAccountDirectory(GetRefundBankAccountUseCase get) {
        this.get = get;
    }

    /** Ánh xạ một lần đọc sang hợp đồng liên module, giữ nguyên bản mã AAD theo chủ. */
    @Override
    public Optional<RefundBankAccountRef> findDestination(String customerAccountCode) {
        return get.findDestination(customerAccountCode).map(detail -> {
            var bank = detail.bankAccount();
            var encrypted = detail.encrypted();
            return new RefundBankAccountRef(bank.bankCode(), bank.accountNumber(), bank.accountHolder(),
                    encrypted.keyVersion(), encrypted.nonceBase64(), encrypted.ciphertextBase64());
        });
    }
}
