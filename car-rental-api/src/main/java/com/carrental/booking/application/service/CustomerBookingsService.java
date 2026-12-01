package com.carrental.booking.application.service;

import com.carrental.booking.application.command.CancelBookingCommand;
import com.carrental.booking.application.command.CreateBookingCommand;
import com.carrental.booking.application.command.DeclareDepositCommand;
import com.carrental.booking.application.port.in.CancelBookingUseCase;
import com.carrental.booking.application.port.in.CreateBookingUseCase;
import com.carrental.booking.application.port.in.CustomerBookingsUseCase;
import com.carrental.booking.application.port.in.DeclareDepositUseCase;
import com.carrental.booking.application.port.in.GetBookingUseCase;
import com.carrental.booking.application.port.in.SearchBookingsUseCase;
import com.carrental.booking.application.query.GetBookingQuery;
import com.carrental.booking.application.query.SearchBookingsQuery;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.booking.application.view.BookingDisplay;
import com.carrental.booking.application.view.BookingDisplayPage;
import com.carrental.booking.application.view.BookingListItem;
import com.carrental.branch.api.BranchDirectory;
import com.carrental.vehicle.api.VehicleDisplayDirectory;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Ghép thông tin hiển thị BR-808 vào kết quả, giữ riêng khỏi lệnh ghi và snapshot ADR-0014. */
@Service
class CustomerBookingsService implements CustomerBookingsUseCase {
    private final CreateBookingUseCase create;
    private final GetBookingUseCase get;
    private final SearchBookingsUseCase search;
    private final CancelBookingUseCase cancel;
    private final DeclareDepositUseCase declarations;
    private final VehicleDisplayDirectory vehicles;
    private final BranchDirectory branches;

    /** Nhận các use case giao dịch hiện có và hai cổng chỉ đọc của module sở hữu. */
    CustomerBookingsService(CreateBookingUseCase create, GetBookingUseCase get, SearchBookingsUseCase search,
            CancelBookingUseCase cancel, DeclareDepositUseCase declarations,
            VehicleDisplayDirectory vehicles, BranchDirectory branches) {
        this.create = create;
        this.get = get;
        this.search = search;
        this.cancel = cancel;
        this.declarations = declarations;
        this.vehicles = vehicles;
        this.branches = branches;
    }

    /** Cấm giao dịch bao ngoài để lệnh tạo commit trước khi truy vấn hiển thị. */
    @Override
    @Transactional(propagation = Propagation.NEVER)
    public BookingDisplay<BookingDetail> create(CreateBookingCommand command) {
        return enrich(create.create(command));
    }

    /** Kiểm quyền và đọc snapshot qua use case trước khi tra dữ liệu hiển thị. */
    @Override
    public BookingDisplay<BookingDetail> get(GetBookingQuery query) {
        return enrich(get.get(query));
    }

    /** Chỉ tra mã của trang đã chọn, mỗi nguồn dữ liệu một lần, giữ nguyên cursor. */
    @Override
    public BookingDisplayPage search(SearchBookingsQuery query) {
        var page = search.search(query);
        if (page.items().isEmpty()) {
            return new BookingDisplayPage(List.of(), page.nextCursor(), page.hasMore());
        }
        var vehicleCodes = page.items().stream().map(BookingListItem::vehicleCode).collect(Collectors.toSet());
        var branchCodes = page.items().stream().map(BookingListItem::branchCode).collect(Collectors.toSet());
        var vehicleDisplay = vehicles.findByCodes(vehicleCodes);
        var branchDisplay = branches.findDisplayByCodes(branchCodes);
        var items = page.items().stream().map(item -> new BookingDisplay<>(item,
                vehicleDisplay.get(item.vehicleCode()), branchDisplay.get(item.branchCode()))).toList();
        return new BookingDisplayPage(items, page.nextCursor(), page.hasMore());
    }

    /** Để giao dịch huỷ và nhả chỗ kết thúc trước khi tra thông tin. */
    @Override
    @Transactional(propagation = Propagation.NEVER)
    public BookingDisplay<BookingDetail> cancel(CancelBookingCommand command) {
        return enrich(cancel.cancel(command));
    }

    /** Để giao dịch khai báo và gia hạn giữ chỗ kết thúc trước khi tra thông tin. */
    @Override
    @Transactional(propagation = Propagation.NEVER)
    public BookingDisplay<BookingDetail> declareDeposit(DeclareDepositCommand command) {
        return enrich(declarations.declare(command));
    }

    /** Chi nhánh theo mã đã lưu của đơn, kể cả khi xe hiện đã chuyển nơi khác. */
    private BookingDisplay<BookingDetail> enrich(BookingDetail detail) {
        var vehicle = vehicles.findByCodes(Set.of(detail.vehicleCode())).get(detail.vehicleCode());
        var branch = branches.findDisplayByCodes(Set.of(detail.branchCode())).get(detail.branchCode());
        return new BookingDisplay<>(detail, vehicle, branch);
    }
}
