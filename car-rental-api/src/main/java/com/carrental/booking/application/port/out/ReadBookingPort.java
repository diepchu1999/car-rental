package com.carrental.booking.application.port.out;

import com.carrental.booking.application.view.ExpiredBookingHold;
import java.time.Instant;
import com.carrental.booking.domain.Booking;
import com.carrental.booking.application.query.BookingPagePosition;
import com.carrental.booking.application.view.BookingListItem;
import com.carrental.booking.application.view.PendingDepositListItem;
import com.carrental.shared.pagination.TimePagePosition;
import java.util.List;
import java.util.Optional;

/** Đọc snapshot trong schema booking; kiểm chủ ở use case và giới hạn thêm ngay tại SQL. */
public interface ReadBookingPort {
    /**
     * BR-103/238/239: chọn đơn chờ có điều kiện thanh toán và còn hạn tại mốc máy chủ.
     *
     * @param asOf mốc xét hạn cho trang hiện tại
     * @param after khoá tạo và mã của dòng cuối trang trước, hoặc {@code null} cho trang đầu
     * @param fetchLimit số dòng tối đa, gồm một dòng để xác định còn trang sau
     * @return phần hàng chờ theo mốc tạo và mã tăng dần
     */
    List<PendingDepositListItem> searchPendingDeposits(Instant asOf, TimePagePosition after, int fetchLimit);

    /** Khoá đơn trong giao dịch ghi khoản thu; use case chịu trách nhiệm giới hạn theo vai và chi nhánh. */
    Optional<Booking> loadForReceipt(String code);

    /** Chỉ cho job nội bộ BR-103, không dùng thay truy vấn đúng chủ của HTTP. */
    Optional<Booking> loadForExpiry(String code);

    /** Đơn chờ đến hạn, kể cả hold đã được job cũ nhả; chỉ đọc schema booking. */
    List<ExpiredBookingHold> findExpiredPending(Instant expiredAt);

    /** BR-238: khoá đơn đúng chủ trước khi ghi; thứ tự khoá booking rồi availability. */
    Optional<Booking> loadOwnedForUpdate(String code, String customerAccountCode);

    /** Sai chủ có cùng kết quả rỗng như không tồn tại; không lọc hạn hoặc tính lại giá (BR-122). */
    Optional<Booking> loadOwned(String code, String customerAccountCode);

    /** Đọc tối đa fetchLimit hàng đúng chủ, sau khóa giảm dần; null là trang đầu, không lọc trạng thái. */
    List<BookingListItem> searchOwned(String customerAccountCode, BookingPagePosition after, int fetchLimit);
}
