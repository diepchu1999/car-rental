package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.WriteRefundDuePort;
import com.carrental.payment.domain.RefundDue;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.sql.Types;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RefundDueWriteAdapter implements WriteRefundDuePort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String insertCode;
    private final String insert;
    RefundDueWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        insertCode = loader.load("sql/payment/try_insert_refund_due_code.sql");
        insert = loader.load("sql/payment/insert_refund_due.sql");
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public boolean tryInsertCode(String code) {
        return SensitiveSql.execute(() -> !jdbc.queryForList(insertCode, Map.of("code", code), Long.class).isEmpty());
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public void insert(RefundDue due) {
        var context = due.context();
        var values = new MapSqlParameterSource().addValue("code", due.code()).addValue("booking", context.bookingCode())
                .addValue("customer", context.customerAccountCode()).addValue("branch", context.branchCode())
                .addValue("amount", due.amount(), Types.NUMERIC).addValue("reason", due.reason().name())
                .addValue("source", due.sourceReceiptCode(), Types.VARCHAR).addValue("sourceAmount", due.sourceReceiptAmount(), Types.NUMERIC)
                .addValue("createdAt", due.createdAt().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("dueAt", due.deadline().dueAt().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("incomplete", due.deadline().calendarIncomplete());
        int count = SensitiveSql.execute(() -> jdbc.update(insert, values));
        if (count != 1) throw new IllegalStateException("Refund obligation requires its reserved public code.");
    }
}
