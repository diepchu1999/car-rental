package com.carrental.identity.api;

import java.util.Optional;

/** BR-215: thông tin chuyển hoàn và bản mã của chính bản ghi vừa đọc, dành cho kế toán và ADMIN. */
public interface RefundBankAccountDirectory {
    Optional<RefundBankAccountRef> findDestination(String customerAccountCode);
}
