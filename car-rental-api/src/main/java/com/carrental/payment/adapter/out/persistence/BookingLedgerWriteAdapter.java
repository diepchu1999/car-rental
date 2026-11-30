package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.WriteBookingLedgerPort;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Khoá theo mã đơn sống tới COMMIT/ROLLBACK, kể cả chưa có dòng sổ; không có lock cục bộ JVM. */
@Repository
class BookingLedgerWriteAdapter implements WriteBookingLedgerPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String lock;
    BookingLedgerWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc; lock = loader.load("sql/payment/lock_booking_ledger.sql");
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public void lock(String bookingCode) {
        SensitiveSql.execute(() -> jdbc.queryForList(lock, Map.of("booking", bookingCode)));
    }
}
