package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.ReadRefundDuePort;
import com.carrental.payment.application.view.PendingRefundListItem;
import com.carrental.payment.domain.*;
import com.carrental.shared.pagination.TimePagePosition;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.sql.Types;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class RefundDueReadAdapter implements ReadRefundDuePort {
    private static final RowMapper<RefundDue> ROW = (rs, row) -> new RefundDue(rs.getString("code"),
            new BookingLedgerContext(rs.getString("booking_code"), rs.getString("customer_account_code"), rs.getString("branch_code")),
            rs.getBigDecimal("amount"), RefundDueReason.valueOf(rs.getString("reason")), rs.getString("source_code"),
            rs.getBigDecimal("source_receipt_amount"), rs.getTimestamp("created_at").toInstant(),
            new RefundDeadline(rs.getTimestamp("due_at").toInstant(), rs.getBoolean("calendar_incomplete")));
    private final NamedParameterJdbcTemplate jdbc;
    private final String byCode;
    private final String byReceipt;
    private final String cancellation;
    private final String pending;
    RefundDueReadAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        byCode = loader.load("sql/payment/read_refund_due_by_code.sql");
        byReceipt = loader.load("sql/payment/read_refund_due_by_receipt.sql");
        cancellation = loader.load("sql/payment/read_cancellation_refund.sql");
        pending = loader.load("sql/payment/search_pending_refunds.sql");
    }

    /** Đọc hạn đã lưu và loại các khoản đã có bản ghi hoàn thành trong cùng snapshot của truy vấn. */
    @Override
    public List<PendingRefundListItem> searchPending(TimePagePosition after, int fetchLimit) {
        return jdbc.query(pending, new MapSqlParameterSource()
                .addValue("afterTime", after == null ? null : after.time().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("afterCode", after == null ? null : after.code(), Types.VARCHAR)
                .addValue("fetchLimit", fetchLimit, Types.INTEGER),
                (row, index) -> new PendingRefundListItem(row.getString("code"), row.getString("booking_code"),
                        row.getString("branch_code"), row.getBigDecimal("amount"), RefundDueReason.valueOf(row.getString("reason")),
                        row.getTimestamp("created_at").toInstant(), row.getTimestamp("due_at").toInstant(),
                        row.getBoolean("calendar_incomplete")));
    }
    @Override public Optional<RefundDue> findByCode(String code) { return one(byCode, Map.of("code", code)); }
    @Override public Optional<RefundDue> findByReceipt(String receiptCode) { return one(byReceipt, Map.of("receipt", receiptCode)); }
    @Override public Optional<RefundDue> findCancellation(String bookingCode) { return one(cancellation, Map.of("booking", bookingCode)); }
    private Optional<RefundDue> one(String query, Map<String, String> parameters) {
        return SensitiveSql.execute(() -> {
            var rows = jdbc.query(query, parameters, ROW);
            if (rows.size() > 1) throw new IllegalStateException("Refund cause is not unique.");
            return rows.stream().findFirst();
        });
    }
}
