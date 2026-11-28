package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.ReadBookingLedgerPort;
import com.carrental.payment.domain.BookingLedgerContext;
import com.carrental.payment.domain.BookingLedgerBalance;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class BookingLedgerReadAdapter implements ReadBookingLedgerPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String balance;
    BookingLedgerReadAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc; balance = loader.load("sql/payment/read_booking_ledger_balance.sql");
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public BookingLedgerBalance balance(BookingLedgerContext context) {
        return SensitiveSql.execute(() -> jdbc.queryForObject(balance, Map.of("booking", context.bookingCode(),
                "customer", context.customerAccountCode(), "branch", context.branchCode()), (rs, row) -> {
            if (!rs.getBoolean("consistent_context")) throw new IllegalStateException("Inconsistent booking ledger context.");
            return new BookingLedgerBalance(rs.getBigDecimal("received"), rs.getBigDecimal("refund_due"));
        }));
    }
}
