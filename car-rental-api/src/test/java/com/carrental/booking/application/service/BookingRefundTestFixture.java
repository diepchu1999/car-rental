package com.carrental.booking.application.service;

import com.carrental.booking.domain.Booking;
import com.carrental.identity.adapter.in.internal.ServiceCallerTestScope;
import com.carrental.identity.api.CallerRef;
import com.carrental.payment.api.ReceiptDirectory;
import com.carrental.payment.api.ReceiptRecording;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Chuẩn bị tiền nhận qua cổng thật và kiểm sổ trực tiếp sau khi giao dịch kết thúc. */
final class BookingRefundTestFixture {
    private final ReceiptDirectory receipts;
    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    BookingRefundTestFixture(ReceiptDirectory receipts, NamedParameterJdbcTemplate jdbc,
            PlatformTransactionManager transactions) {
        this.receipts = receipts;
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
    }

    void recordPartialReceipt(Booking booking, long amount) {
        var bank = booking.paymentTerms().orElseThrow();
        var input = new ReceiptRecording(booking.code(), booking.customerAccountCode(), booking.branchCode(),
                bank.bankCode(), bank.accountNumber(), BigDecimal.valueOf(amount), random(), null, random(), random());
        try (var scope = ServiceCallerTestScope.open(new CallerRef("TK-ACTOR1", Set.of("ACCOUNTANT"), null))) {
            transaction.executeWithoutResult(status -> receipts.record(input));
        }
    }

    List<Obligation> obligations(Booking booking) {
        return jdbc.query("""
                SELECT amount, reason, source_receipt_id IS NULL AS from_cancellation, created_at
                FROM payment.refund_due
                WHERE booking_code = :code
                """, Map.of("code", booking.code()),
                (row, index) -> new Obligation(row.getBigDecimal("amount"), row.getString("reason"),
                        row.getBoolean("from_cancellation"), row.getObject("created_at", OffsetDateTime.class).toInstant()));
    }

    record Obligation(BigDecimal amount, String reason, boolean fromCancellation, Instant createdAt) {
        static Obligation cancellation(long amount, String reason, Instant at) {
            return new Obligation(BigDecimal.valueOf(amount), reason, true, at);
        }
    }

    private static String random() {
        return UUID.randomUUID().toString();
    }
}
