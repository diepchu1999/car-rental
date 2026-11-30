package com.carrental.booking.application.service;

import com.carrental.booking.application.port.in.SearchPendingDepositsUseCase;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.application.view.PendingDepositListItem;
import com.carrental.identity.api.CallerDirectory;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.pagination.CursorPage;
import com.carrental.shared.pagination.CursorPageQuery;
import com.carrental.shared.pagination.TimeCursorCodec;
import com.carrental.shared.pagination.TimePagePosition;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-213/238/239/803: đọc hàng chờ của kế toán từ đơn, không gia hạn hoặc chốt tiền. */
@Service
class PendingDepositQueryService implements SearchPendingDepositsUseCase {
    private static final TimeCursorCodec CURSORS = new TimeCursorCodec("pending-deposits", "DT-[0-9]{2}(0[1-9]|1[0-2])-[A-Z0-9]{6}");
    private final CallerDirectory callers;
    private final ReadBookingPort reads;
    private final Clock clock;

    /** Nhận cổng danh tính, truy vấn đơn và đồng hồ dùng chung để xét hạn theo BR-103. */
    PendingDepositQueryService(CallerDirectory callers, ReadBookingPort reads, Clock clock) {
        this.callers = callers;
        this.reads = reads;
        this.clock = clock;
    }

    /** Kiểm vai trước cursor. Đọc tại một mốc máy chủ cho cả trang, gồm cả đơn đã báo chuyển còn hạn. */
    @Override
    @Transactional(readOnly = true)
    public CursorPage<PendingDepositListItem> search(CursorPageQuery query) {
        var caller = callers.current();
        if (!caller.hasRole("ACCOUNTANT") && !caller.hasRole("ADMIN")) {
            throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        }
        var after = CURSORS.decode(query.cursor(), caller.accountCode());
        var rows = reads.searchPendingDeposits(clock.instant().truncatedTo(ChronoUnit.MICROS), after, query.limit() + 1);
        return CursorPage.fromFetched(rows, query.limit(),
                item -> CURSORS.encode(new TimePagePosition(item.createdAt(), item.code()), caller.accountCode()));
    }
}
