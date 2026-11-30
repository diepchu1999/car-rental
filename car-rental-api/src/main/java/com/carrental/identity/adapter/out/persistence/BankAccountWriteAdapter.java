package com.carrental.identity.adapter.out.persistence;

import com.carrental.identity.application.port.out.WriteBankAccountPort;
import com.carrental.identity.domain.ProtectedBankAccount;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.ZoneOffset;

/** BR-214: UPSERT nguyên tử cả phong bì, không thể ghép số/tên của hai lượt cập nhật. */
@Repository
class BankAccountWriteAdapter implements WriteBankAccountPort {
    private final NamedParameterJdbcTemplate jdbc;
    private final String sql;
    BankAccountWriteAdapter(NamedParameterJdbcTemplate jdbc, SqlLoader loader) {
        this.jdbc = jdbc; this.sql = loader.load("sql/identity/save_bank_account.sql");
    }
    @Override @Transactional(propagation = Propagation.MANDATORY)
    public void save(String owner, ProtectedBankAccount bankAccount, Instant updatedAt) {
        SensitiveSql.execute(() -> {
            var params = new MapSqlParameterSource().addValue("accountCode", owner)
                    .addValue("version", bankAccount.keyVersion()).addValue("nonce", bankAccount.nonceBase64())
                    .addValue("ciphertext", bankAccount.ciphertextBase64()).addValue("updatedAt", updatedAt.atOffset(ZoneOffset.UTC));
            if (jdbc.update(sql, params) != 1) throw new IllegalStateException("Bank account owner is missing.");
            return null;
        });
    }
}
