package com.carrental.branch.application.port.in;

import com.carrental.branch.application.view.BranchDisplayDetail;
import java.util.List;
import java.util.Set;

/** Đọc thông tin hiển thị BR-808 cho các mã trong cùng một lô. */
public interface FindBranchDisplayUseCase {
    /** Mã không tồn tại vắng khỏi kết quả. Lỗi đọc được truyền cho bên gọi. */
    List<BranchDisplayDetail> findDisplayByCodes(Set<String> codes);
}
