package com.carrental.booking.application.port.in;

import com.carrental.booking.application.view.PendingDepositListItem;
import com.carrental.shared.pagination.CursorPage;
import com.carrental.shared.pagination.CursorPageQuery;

/** Cổng đọc hàng chờ xác nhận cọc của kế toán và ADMIN (BR-213/803). */
public interface SearchPendingDepositsUseCase {
    /**
     * @param query kích thước trang và cursor của chính người đọc
     * @return đơn còn hạn cần đối chiếu cọc, gồm cả đơn đã báo chuyển
     */
    CursorPage<PendingDepositListItem> search(CursorPageQuery query);
}
