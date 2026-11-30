package com.carrental.booking.adapter.out.persistence;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.carrental.booking.application.view.ExpiredBookingHold;
import java.time.Instant;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.domain.Booking;
import com.carrental.booking.application.query.BookingPagePosition;
import com.carrental.booking.application.view.BookingListItem;
import com.carrental.booking.application.view.PendingDepositListItem;
import com.carrental.shared.pagination.TimePagePosition;
import com.carrental.shared.sql.SqlLoader;
import com.carrental.shared.sql.SensitiveSql;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Repository;

/** Đọc header đúng chủ và các dòng bất biến cùng schema, không định giá lại (ADR-0008/0014). */
@Repository
class BookingReadAdapter implements ReadBookingPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String find;
    private final String lock;
    private final String lines;
    private final String search;
    private final String forExpiry;
    private final String forReceipt;
    private final String expiredPending;
    private final String pendingDeposits;

    /** Tải SQL một lần khi lắp bean. */
    BookingReadAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        find = loader.load(BookingSqlPaths.FIND_OWNED);
        lock = loader.load("sql/booking/lock_owned_booking.sql");
        lines = loader.load(BookingSqlPaths.FIND_LINES);
        search = loader.load(BookingSqlPaths.SEARCH_OWNED);
        forExpiry = loader.load(BookingSqlPaths.FIND_FOR_EXPIRY);
        forReceipt = loader.load("sql/booking/lock_booking_for_receipt.sql");
        expiredPending = loader.load(BookingSqlPaths.FIND_EXPIRED_PENDING);
        pendingDeposits = loader.load("sql/booking/search_pending_deposits.sql");
    }

    /** Chỉ đọc các trường đối soát trong schema booking. Áp giới hạn ngay trong PostgreSQL. */
    @Override
    public List<PendingDepositListItem> searchPendingDeposits(Instant asOf, TimePagePosition after, int fetchLimit) {
        return jdbc.query(pendingDeposits, new MapSqlParameterSource()
                .addValue("asOf", BookingJdbcValues.timestamp(asOf), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("afterTime", after == null ? null : BookingJdbcValues.timestamp(after.time()), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("afterCode", after == null ? null : after.code(), Types.VARCHAR)
                .addValue("fetchLimit", fetchLimit, Types.INTEGER), BookingRowMappers.PENDING_DEPOSIT);
    }

    /** Đọc cho job, không kiểm CallerDirectory ngoài HTTP, không định giá lại. */
    @Override
    public Optional<Booking> loadForExpiry(String code) {
        return SensitiveSql.execute(() -> DataAccessUtils.optionalResult(jdbc.query(forExpiry, Map.of("code", code), BookingRowMappers.HEADER))
                .map(header -> header.booking(jdbc.query(lines, Map.of("bookingId", header.id()), BookingRowMappers.LINE))));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Booking> loadForReceipt(String code) {
        return SensitiveSql.execute(() -> DataAccessUtils.optionalResult(jdbc.query(forReceipt, Map.of("code", code), BookingRowMappers.HEADER))
                .map(header -> header.booking(jdbc.query(lines, Map.of("bookingId", header.id()), BookingRowMappers.LINE))));
    }

    /** Dùng hạn đã đóng băng, trả tham chiếu tối thiểu thay vì tải mọi dòng giá. */
    @Override
    public List<ExpiredBookingHold> findExpiredPending(Instant expiredAt) {
        return jdbc.query(expiredPending, new MapSqlParameterSource()
                        .addValue("expiredAt", BookingJdbcValues.timestamp(expiredAt), Types.TIMESTAMP_WITH_TIMEZONE),
                (row, index) -> new ExpiredBookingHold(row.getString("code"), row.getString("reservation_code")));
    }

    /** Không truy vấn dòng con khi sai chủ; không nuốt lỗi toàn vẹn hoặc dữ liệu hỏng. */
    @Override
    public Optional<Booking> loadOwned(String code, String customerAccountCode) {
        return SensitiveSql.execute(() -> DataAccessUtils.optionalResult(jdbc.query(find,
                Map.of("code", code, "customerAccountCode", customerAccountCode), BookingRowMappers.HEADER))
                .map(header -> header.booking(jdbc.query(lines, Map.of("bookingId", header.id()), BookingRowMappers.LINE))));
    }

    /** Khoá tồn tại đến cuối use case; không cho gọi ngoài transaction rồi mất khoá ngay. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Booking> loadOwnedForUpdate(String code, String customerAccountCode) {
        return SensitiveSql.execute(() -> DataAccessUtils.optionalResult(jdbc.query(lock,
                Map.of("code", code, "customerAccountCode", customerAccountCode), BookingRowMappers.HEADER))
                .map(header -> header.booking(jdbc.query(lines, Map.of("bookingId", header.id()), BookingRowMappers.LINE))));
    }

    /** Một truy vấn metadata có LIMIT tại PostgreSQL; không tải aggregate/dòng giá từng đơn. */
    @Override
    public List<BookingListItem> searchOwned(String customerAccountCode, BookingPagePosition after, int fetchLimit) {
        return jdbc.query(search, new MapSqlParameterSource()
                .addValue("customerAccountCode", customerAccountCode, Types.VARCHAR)
                .addValue("afterCreatedAt", after == null ? null : BookingJdbcValues.timestamp(after.createdAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("afterCode", after == null ? null : after.code(), Types.VARCHAR)
                .addValue("fetchLimit", fetchLimit, Types.INTEGER), BookingRowMappers.LIST_ITEM);
    }
}
