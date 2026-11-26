package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.WriteReceiptIdempotencyPort;
import com.carrental.payment.application.view.ReceiptIdempotencyClaim;
import com.carrental.payment.domain.ReceiptIdempotency;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.sql.Types;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Không giữ key/body nguyên bản; cả hash và kết quả vẫn thuộc phạm vi SQL nhạy cảm. */
@Repository
class ReceiptIdempotencyWriteAdapter implements WriteReceiptIdempotencyPort {
    private static final RowMapper<ReceiptIdempotency> ROW = (rs, row) -> new ReceiptIdempotency(
            rs.getString("actor_account_code"), rs.getString("key_hash"), rs.getString("request_hash"),
            rs.getString("receipt_code"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("expires_at").toInstant());
    private final NamedParameterJdbcTemplate jdbc;
    private final String claim;
    private final String lock;
    private final String replace;
    ReceiptIdempotencyWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        claim = loader.load("sql/payment/claim_receipt_idempotency.sql");
        lock = loader.load("sql/payment/lock_receipt_idempotency.sql");
        replace = loader.load("sql/payment/replace_receipt_idempotency_code.sql");
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public ReceiptIdempotencyClaim claim(ReceiptIdempotency proposed) {
        return SensitiveSql.execute(() -> {
            var rows = jdbc.query(claim, parameters(proposed), ROW);
            if (rows.size() == 1) return new ReceiptIdempotencyClaim(rows.getFirst(), true);
            if (!rows.isEmpty()) throw new IllegalStateException("Expected one receipt idempotency claim.");
            var existing = jdbc.query(lock, parameters(proposed), ROW);
            if (existing.size() != 1) throw new IllegalStateException("Receipt idempotency claim disappeared.");
            return new ReceiptIdempotencyClaim(existing.getFirst(), false);
        });
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public void replaceCode(ReceiptIdempotency claimed, String code) {
        int count = SensitiveSql.execute(() -> jdbc.update(replace, parameters(claimed).addValue("replacement", code)));
        if (count != 1) throw new IllegalStateException("Receipt idempotency claim no longer matches.");
    }
    private static MapSqlParameterSource parameters(ReceiptIdempotency value) {
        return new MapSqlParameterSource().addValue("actor", value.actorAccountCode()).addValue("keyHash", value.keyHash())
                .addValue("requestHash", value.requestHash()).addValue("code", value.receiptCode())
                .addValue("createdAt", value.createdAt().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("expiresAt", value.expiresAt().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE);
    }
}
