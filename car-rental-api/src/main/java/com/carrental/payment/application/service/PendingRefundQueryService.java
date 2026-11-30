package com.carrental.payment.application.service;

import com.carrental.identity.api.CallerDirectory;
import com.carrental.payment.application.port.in.SearchPendingRefundsUseCase;
import com.carrental.payment.application.port.out.ReadRefundDuePort;
import com.carrental.payment.application.view.PendingRefundListItem;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.pagination.CursorPage;
import com.carrental.shared.pagination.CursorPageQuery;
import com.carrental.shared.pagination.TimeCursorCodec;
import com.carrental.shared.pagination.TimePagePosition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-215/803: kế toán đọc các khoản cần hoàn, không mở dữ liệu ngân hàng. */
@Service
class PendingRefundQueryService implements SearchPendingRefundsUseCase {
    private static final TimeCursorCodec CURSORS = new TimeCursorCodec("pending-refunds", "TT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{8}");
    private final CallerDirectory callers;
    private final ReadRefundDuePort reads;

    /** Dùng danh tính hiện tại và nguồn đọc sổ tiền để giới hạn quyền độc lập với cursor. */
    PendingRefundQueryService(CallerDirectory callers, ReadRefundDuePort reads) {
        this.callers = callers;
        this.reads = reads;
    }

    /** Dùng hạn hoàn đã đóng băng. Tài khoản ngân hàng chỉ được đọc ở thao tác chuẩn bị chuyển khoản. */
    @Override
    @Transactional(readOnly = true)
    public CursorPage<PendingRefundListItem> search(CursorPageQuery query) {
        var caller = callers.current();
        if (!caller.hasRole("ACCOUNTANT") && !caller.hasRole("ADMIN")) {
            throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        }
        var after = CURSORS.decode(query.cursor(), caller.accountCode());
        var rows = reads.searchPending(after, query.limit() + 1);
        return CursorPage.fromFetched(rows, query.limit(),
                item -> CURSORS.encode(new TimePagePosition(item.dueAt(), item.code()), caller.accountCode()));
    }
}
