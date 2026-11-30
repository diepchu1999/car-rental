package com.carrental.payment.application.port.out;

import com.carrental.payment.domain.RefundDue;
import com.carrental.payment.application.view.PendingRefundListItem;
import com.carrental.shared.pagination.TimePagePosition;
import java.util.List;
import java.util.Optional;

public interface ReadRefundDuePort {
    /**
     * BR-215: lọc khoản chưa có bản ghi hoàn thành, giữ cả khoản quá hạn.
     *
     * @param after hạn hoàn và mã cuối trang trước, hoặc {@code null} cho trang đầu
     * @param fetchLimit số dòng tối đa, gồm một dòng để xác định còn trang sau
     * @return khoản chưa hoàn theo hạn và mã tăng dần
     */
    List<PendingRefundListItem> searchPending(TimePagePosition after, int fetchLimit);

    Optional<RefundDue> findByCode(String code);
    Optional<RefundDue> findByReceipt(String receiptCode);
    Optional<RefundDue> findCancellation(String bookingCode);
}
