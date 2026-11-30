package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.WriteRefundCompletionPort;
import com.carrental.payment.domain.RefundCompletion;
import com.carrental.payment.domain.RefundCompletionKey;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SensitiveSqlFailure;
import com.carrental.shared.sql.SqlLoader;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Chiếm khoá phát lại và ghi bản hoàn trong transaction của use case BR-213/215. */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
class RefundCompletionWriteAdapter implements WriteRefundCompletionPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String claim;
    private final String lockKey;
    private final String insertCode;
    private final String insert;

    /** Nạp SQL của cơ chế claim và ghi sổ, mỗi thao tác gọi một câu đã đặt tên. */
    RefundCompletionWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        claim = loader.load("sql/payment/claim_refund_completion_idempotency.sql");
        lockKey = loader.load("sql/payment/lock_refund_completion_idempotency.sql");
        insertCode = loader.load("sql/payment/try_insert_refund_completion_code.sql");
        insert = loader.load("sql/payment/insert_refund_completion.sql");
    }

    /** Claim tại CSDL giữ khoá tới commit. Đọc lại fingerprint khi đụng một key còn hạn. */
    @Override
    public Optional<String> claim(RefundCompletionKey key) {
        var parameters = new MapSqlParameterSource().addValue("actor", key.actorAccountCode())
                .addValue("keyHash", key.keyHash()).addValue("requestHash", key.requestHash())
                .addValue("refundCode", key.refundCode()).addValue("at", key.createdAt().atOffset(ZoneOffset.UTC))
                .addValue("expiresAt", key.expiresAt().atOffset(ZoneOffset.UTC));
        return SensitiveSql.execute(() -> {
            var won = jdbc.queryForList(claim, parameters, String.class);
            if (won.size() == 1) return Optional.empty();
            if (!won.isEmpty()) throw new IllegalStateException("Expected at most one refund idempotency claim.");
            return Optional.ofNullable(jdbc.queryForObject(lockKey, parameters, String.class));
        });
    }

    /** Thử giữ mã nghiệp vụ mới, trả false khi trùng mã. */
    @Override
    public boolean tryInsertCode(String code) {
        return SensitiveSql.execute(() -> !jdbc.queryForList(insertCode, Map.of("code", code), Long.class).isEmpty());
    }

    /** Sao tiền và bản mã tại CSDL, dịch vi phạm đúng UNIQUE của khoản nguồn thành lỗi 409. */
    @Override
    public boolean insert(RefundCompletion completion) {
        var parameters = new MapSqlParameterSource().addValue("code", completion.code()).addValue("refundCode", completion.refundCode())
                .addValue("reference", completion.destinationReference()).addValue("actor", completion.actorAccountCode())
                .addValue("role", completion.actorRole()).addValue("at", completion.completedAt().atOffset(ZoneOffset.UTC));
        try {
            int count = SensitiveSql.execute(() -> jdbc.update(insert, parameters));
            if (count > 1) throw new IllegalStateException("Expected at most one refund completion.");
            return count == 1;
        } catch (SensitiveSqlFailure failure) {
            if ("23505".equals(failure.sqlState()) && "uq_payment_refund_completion_due".equals(failure.constraint())) {
                throw DomainException.conflict(ErrorCode.REFUND_ALREADY_COMPLETED);
            }
            throw failure;
        }
    }
}
