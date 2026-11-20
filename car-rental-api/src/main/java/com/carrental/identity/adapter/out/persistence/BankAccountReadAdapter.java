package com.carrental.identity.adapter.out.persistence;

import com.carrental.identity.application.port.out.ReadBankAccountPort;
import com.carrental.identity.domain.ProtectedBankAccount;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.Map;
import java.util.Optional;

/** BR-214: SQL và RowMapper cùng trong biên che log kể cả khi JDBC lỗi. */
@Repository
class BankAccountReadAdapter implements ReadBankAccountPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String sql;
    BankAccountReadAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc; this.sql = loader.load("sql/identity/find_bank_account.sql");
    }
    @Override public Optional<ProtectedBankAccount> findByAccountCode(String accountCode) {
        return SensitiveSql.execute(() -> DataAccessUtils.optionalResult(jdbc.query(sql, Map.of("accountCode", accountCode),
                (row, index) -> new ProtectedBankAccount(row.getInt("key_version"), row.getString("nonce"), row.getString("ciphertext")))));
    }
}
