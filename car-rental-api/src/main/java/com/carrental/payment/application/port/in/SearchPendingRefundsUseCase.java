package com.carrental.payment.application.port.in;

import com.carrental.payment.application.view.PendingRefundListItem;
import com.carrental.shared.pagination.CursorPage;
import com.carrental.shared.pagination.CursorPageQuery;

/** Cổng đọc các khoản còn phải hoàn của kế toán và ADMIN (BR-215/803). */
public interface SearchPendingRefundsUseCase {
    /**
     * @param query kích thước trang và cursor của chính người đọc
     * @return các khoản còn phải hoàn theo hạn đã lưu, kể cả khoản quá hạn
     */
    CursorPage<PendingRefundListItem> search(CursorPageQuery query);
}
