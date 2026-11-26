package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.WriteReceiptPort;
import com.carrental.payment.domain.PaymentReceipt;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import com.carrental.shared.sql.*;
import java.sql.Types;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class ReceiptWriteAdapter implements WriteReceiptPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String insertCode;
    private final String insertReceipt;
    ReceiptWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc;
        insertCode = loader.load("sql/payment/try_insert_receipt_code.sql");
        insertReceipt = loader.load("sql/payment/insert_receipt.sql");
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public boolean tryInsertCode(String code) {
        return SensitiveSql.execute(() -> !jdbc.queryForList(insertCode, Map.of("code", code), Long.class).isEmpty());
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public void insert(PaymentReceipt receipt) {
        var input = receipt.input();
        var params = new MapSqlParameterSource().addValue("code", receipt.code()).addValue("booking", input.bookingCode())
                .addValue("customer", input.customerAccountCode()).addValue("branch", input.branchCode())
                .addValue("bank", input.companyBankCode()).addValue("account", input.companyAccountNumber())
                .addValue("reference", input.bankTransactionReference()).addValue("amount", input.amount(), Types.NUMERIC)
                .addValue("actor", receipt.actorAccountCode()).addValue("role", receipt.actorRole())
                .addValue("actingFor", receipt.actingForRole(), Types.VARCHAR).addValue("reason", input.overrideReason(), Types.VARCHAR)
                .addValue("at", receipt.recordedAt().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE);
        try {
            int changed = SensitiveSql.execute(() -> jdbc.update(insertReceipt, params));
            if (changed != 1) throw new IllegalStateException("Receipt requires its reserved public code.");
        } catch (SensitiveSqlFailure failure) {
            if ("23505".equals(failure.sqlState()) && "uq_payment_receipt_bank_transaction".equals(failure.constraint())) {
                throw DomainException.conflict(ErrorCode.PAYMENT_TRANSACTION_ALREADY_RECORDED);
            }
            throw failure;
        }
    }
}
