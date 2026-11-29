package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.WriteRefundDestinationPort;
import com.carrental.payment.domain.RefundDestinationSnapshot;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Lưu bản mã đích theo khoản hoàn đã kiểm với câu INSERT cùng schema. */
@Repository
class RefundDestinationWriteAdapter implements WriteRefundDestinationPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String insert;

    /** Nạp SQL lưu bản sao và dấu vết người chuẩn bị. */
    RefundDestinationWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        this.insert = loader.load("sql/payment/insert_refund_destination_snapshot.sql");
    }

    /** Chỉ ghi phong bì mã hoá trong transaction chuẩn bị, có che giá trị tham số và lỗi SQL. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void insert(RefundDestinationSnapshot snapshot) {
        var parameters = new MapSqlParameterSource().addValue("refundCode", snapshot.refundCode())
                .addValue("reference", snapshot.reference()).addValue("keyVersion", snapshot.keyVersion())
                .addValue("nonce", snapshot.nonce()).addValue("ciphertext", snapshot.ciphertext())
                .addValue("actor", snapshot.actorAccountCode()).addValue("at", snapshot.preparedAt().atOffset(ZoneOffset.UTC));
        int count = SensitiveSql.execute(() -> jdbc.update(insert, parameters));
        if (count != 1) throw new IllegalStateException("Expected one prepared refund destination.");
    }
}
