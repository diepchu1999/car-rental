package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.ReadRefundCompletionPort;
import com.carrental.payment.application.view.RefundCompletionDetail;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Đọc kết quả hoàn bất biến theo mã khoản phải hoàn. */
@Repository
class RefundCompletionReadAdapter implements ReadRefundCompletionPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String read;

    /** Nạp câu đọc sổ chỉ trả các trường công khai của kết quả. */
    RefundCompletionReadAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        this.read = loader.load("sql/payment/read_refund_completion.sql");
    }

    /** Tối đa một kết quả vì mỗi khoản phải hoàn chỉ được đánh dấu một lần. */
    @Override
    public Optional<RefundCompletionDetail> findByRefundCode(String refundCode) {
        return SensitiveSql.execute(() -> DataAccessUtils.optionalResult(jdbc.query(read,
                Map.of("refundCode", refundCode), (row, index) -> new RefundCompletionDetail(row.getString("code"),
                        row.getString("refund_code"), row.getBigDecimal("amount"), row.getTimestamp("completed_at").toInstant()))));
    }
}
