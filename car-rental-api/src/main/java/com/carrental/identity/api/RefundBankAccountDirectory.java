package com.carrental.identity.api;

import java.util.Optional;

/** BR-215: thông tin chuyển hoàn và bản mã của chính bản ghi vừa đọc, dành cho kế toán và ADMIN. */
public interface RefundBankAccountDirectory {
    /** Đọc một bản tài khoản đã đăng ký trong transaction chuẩn bị hoàn, rỗng khi chưa có. */
    Optional<RefundBankAccountRef> findDestination(String customerAccountCode);
}
