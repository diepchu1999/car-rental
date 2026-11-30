package com.carrental.audit.adapter.out.persistence;

import com.carrental.audit.application.port.out.WriteAuditEventPort;
import com.carrental.audit.domain.AuditEvent;
import com.carrental.audit.domain.BankAccountViewAuditEvent;
import com.carrental.audit.domain.PaymentReceiptAuditEvent;
import com.carrental.audit.domain.RefundCompletionAuditEvent;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Native SQL append-only. Lỗi ghi audit được trả về để use case chặn dữ liệu nhạy cảm. */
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
        insertView(event.actorAccountCode(), event.action(), event.subjectAccountCode(), event.resourceCode(),
                event.occurredAt(), event.requestId());
    }

    /** Mỗi lượt xem ghi đúng một hàng, kể cả các lượt cùng requestId. */
    @Override
    public void insertBankAccountView(BankAccountViewAuditEvent event) {
        insertView(event.actorAccountCode(), event.action(), event.subjectAccountCode(), event.refundCode(),
                event.occurredAt(), event.requestId());
    }

    /** Hai hành động xem chỉ dùng các cột truy vết của audit. */
    private void insertView(String actor, String action, String subject, String resource, Instant at, String requestId) {
        int count = jdbc.update(insertSql, Map.of("actor", actor, "action", action,
                "subject", subject, "resource", resource,
                "at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC), "requestId", requestId));
        if (count != 1) throw new IllegalStateException("Audit insert did not write exactly one event.");
    }
}
