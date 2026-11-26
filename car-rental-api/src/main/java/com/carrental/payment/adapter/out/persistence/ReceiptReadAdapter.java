package com.carrental.payment.adapter.out.persistence;

import com.carrental.payment.application.port.out.ReadReceiptPort;
import com.carrental.payment.domain.PaymentReceipt;
import com.carrental.payment.domain.ReceiptInput;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ReceiptReadAdapter implements ReadReceiptPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String read;
    ReceiptReadAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc; read = loader.load("sql/payment/read_receipt.sql");
    }
    @Override public Optional<PaymentReceipt> findByCode(String code) {
        return SensitiveSql.execute(() -> jdbc.query(read, Map.of("code", code), (rs, row) -> new PaymentReceipt(rs.getString("code"),
                new ReceiptInput(rs.getString("booking_code"), rs.getString("customer_account_code"), rs.getString("branch_code"),
                        rs.getString("company_bank_code"), rs.getString("company_account_number"), rs.getBigDecimal("amount"),
                        rs.getString("bank_transaction_reference"), rs.getString("override_reason")),
                rs.getString("recorded_by_account_code"), rs.getString("recorded_by_role"), rs.getTimestamp("recorded_at").toInstant()))
                .stream().findFirst());
    }
}
