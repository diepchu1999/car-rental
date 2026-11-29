package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.RefundCompletion;
import com.carrental.payment.domain.RefundCompletionKey;
import java.util.Optional;

public interface WriteRefundCompletionPort {
    /** Rỗng khi vừa chiếm key, hoặc fingerprint đã lưu nếu key còn hạn. */
    Optional<String> claim(RefundCompletionKey key);
    boolean tryInsertCode(String code);
    /** False khi không có bản sao hợp lệ cho khoản hoàn. Xung đột ghi hai lần do CSDL chặn. */
    boolean insert(RefundCompletion completion);
}
