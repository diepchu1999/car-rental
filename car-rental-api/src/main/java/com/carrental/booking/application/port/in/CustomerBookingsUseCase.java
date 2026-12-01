package com.carrental.booking.application.port.in;

import com.carrental.booking.application.command.CancelBookingCommand;
import com.carrental.booking.application.command.CreateBookingCommand;
import com.carrental.booking.application.command.DeclareDepositCommand;
import com.carrental.booking.application.query.GetBookingQuery;
import com.carrental.booking.application.query.SearchBookingsQuery;
import com.carrental.booking.application.view.BookingDetail;
import com.carrental.booking.application.view.BookingDisplay;
import com.carrental.booking.application.view.BookingDisplayPage;

/** Thực hiện yêu cầu của khách và bổ sung thông tin hiển thị BR-808 sau khi có kết quả. */
public interface CustomerBookingsUseCase {
    /** Tạo hoặc phát lại đơn, sau đó đọc xe và chi nhánh hiện tại. */
    BookingDisplay<BookingDetail> create(CreateBookingCommand command);

    /** Đọc chi tiết đơn riêng của khách cùng thông tin hiển thị. */
    BookingDisplay<BookingDetail> get(GetBookingQuery query);

    /** Đọc đúng trang đơn của khách, lấy thông tin hiển thị theo lô. */
    BookingDisplayPage search(SearchBookingsQuery query);

    /** Huỷ đơn rồi đọc xe và chi nhánh sau commit. */
    BookingDisplay<BookingDetail> cancel(CancelBookingCommand command);

    /** Báo đã chuyển cọc rồi đọc xe và chi nhánh sau commit. */
    BookingDisplay<BookingDetail> declareDeposit(DeclareDepositCommand command);
}
