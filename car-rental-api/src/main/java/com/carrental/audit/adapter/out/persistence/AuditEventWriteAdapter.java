package com.carrental.audit.adapter.out.persistence;

import com.carrental.audit.application.port.out.WriteAuditEventPort;
import com.carrental.audit.domain.AuditEvent;
import com.carrental.audit.domain.PaymentReceiptAuditEvent;
import com.carrental.audit.domain.RefundCompletionAuditEvent;
import com.carrental.shared.sql.SensitiveSql;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import com.carrental.shared.sql.SqlLoader;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

/** Native SQL append-only, không nuốt lỗi để caller không mở ảnh khi audit chưa được ghi. */
@Repository
class AuditEventWriteAdapter implements WriteAuditEventPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String insertSql;
    private final String insertPaymentSql;

    /** Tải SQL một lần từ tài nguyên module audit. */
    AuditEventWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        this.insertSql = loader.load("sql/audit/insert_event.sql");
        this.insertPaymentSql = loader.load("sql/audit/insert_payment_receipt_event.sql");
    }

    /** Lý do là văn bản tự do: che SQL/bind/exception, kể cả profile sql-log. */
    @Override
    public void insertPaymentReceipt(PaymentReceiptAuditEvent event) {
        insertPaymentEvent(new MapSqlParameterSource()
                    .addValue("actor", event.actorAccountCode()).addValue("action", event.action())
                    .addValue("subject", event.subjectAccountCode()).addValue("resource", event.receiptCode())
                    .addValue("at", OffsetDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC))
                    .addValue("requestId", event.requestId()).addValue("booking", event.bookingCode())
                    .addValue("amount", event.amount()).addValue("role", event.actorRole())
                    .addValue("actingFor", event.actingForRole()).addValue("reason", event.overrideReason()));
    }

    /** Ghi sự kiện hoàn thành với đúng mã bản ghi và vai thực hiện. */
    @Override
    public void insertRefundCompletion(RefundCompletionAuditEvent event) {
        insertPaymentEvent(new MapSqlParameterSource()
                .addValue("actor", event.actorAccountCode()).addValue("action", "PAYMENT_REFUND_COMPLETED")
                .addValue("subject", event.subjectAccountCode()).addValue("resource", event.completionCode())
                .addValue("at", OffsetDateTime.ofInstant(event.completedAt(), ZoneOffset.UTC))
                .addValue("requestId", event.requestId()).addValue("booking", event.bookingCode())
                .addValue("amount", event.amount()).addValue("role", event.actorRole())
                .addValue("actingFor", null, java.sql.Types.VARCHAR).addValue("reason", null, java.sql.Types.VARCHAR));
    }

    /** Hai thao tác tiền chung câu INSERT và cùng bảo vệ dữ liệu tham số và lỗi SQL. */
    private void insertPaymentEvent(MapSqlParameterSource parameters) {
        SensitiveSql.execute(() -> {
            int count = jdbc.update(insertPaymentSql, parameters);
            if (count != 1) throw new IllegalStateException("Payment audit must write exactly one event.");
            return null;
        });
    }

    /** Kiểm số dòng ghi, không có ON CONFLICT bỏ mất một lượt mở. */
    @Override
    public void insert(AuditEvent event) {
        int count = jdbc.update(insertSql, Map.of("actor", event.actorAccountCode(), "action", event.action(),
                "subject", event.subjectAccountCode(), "resource", event.resourceCode(),
                "at", OffsetDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC), "requestId", event.requestId()));
        if (count != 1) throw new IllegalStateException("Audit insert did not write exactly one event.");
    }
}
