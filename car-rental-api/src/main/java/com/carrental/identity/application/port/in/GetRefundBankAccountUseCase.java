package com.carrental.identity.application.port.in;

import com.carrental.identity.application.view.RefundBankAccountDetail;
import java.util.Optional;

/** Cổng mở thông tin tài khoản đích dành riêng cho thao tác hoàn tiền BR-215. */
public interface GetRefundBankAccountUseCase {
    /** Trả bản mã cùng dữ liệu giải mã của đúng chủ, sau khi kiểm vai nghiệp vụ. */
    Optional<RefundBankAccountDetail> findDestination(String customerAccountCode);
}
