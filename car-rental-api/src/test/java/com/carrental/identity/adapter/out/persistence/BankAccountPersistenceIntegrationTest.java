package com.carrental.identity.adapter.out.persistence;

import com.carrental.PostgresTestConfiguration;
import com.carrental.identity.application.port.out.BankAccountCryptoPort;
import com.carrental.identity.application.port.out.ReadBankAccountPort;
import com.carrental.identity.application.port.out.WriteBankAccountPort;
import com.carrental.identity.domain.BankAccount;
import com.carrental.identity.domain.ProtectedBankAccount;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SensitiveSqlFailure;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

/** PostgreSQL/Flyway/AES thật; không đọc .env hoặc CSDL local. Có thể chạy thêm profile sql-log. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(PostgresTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional
class BankAccountPersistenceIntegrationTest extends IdentityDatabaseTestSupport {
    private static final Instant NOW = Instant.parse("2026-11-19T03:00:00Z");
    private static final BankAccount BANK = new BankAccount("LOCAL PRIVATE BANK", "00000123456789", "LOCAL PRIVATE HOLDER");
    @Autowired BankAccountCryptoPort crypto;
    @Autowired ReadBankAccountPort reads;
    @Autowired WriteBankAccountPort writes;
    @Autowired PlatformTransactionManager transactions;
    @Autowired Environment environment;

    /** Đọc row độc lập chứng minh không cột rõ; cập nhật thay toàn bộ phong bì, giữ đúng một hàng. */
    @Test void storesOnlyCiphertextAndUpsertsOneRow() {
        String owner = owner();
        assertTrue(reads.findByAccountCode(owner).isEmpty());
        var sealed = crypto.protect(BANK, owner); writes.save(owner, sealed, NOW);
        assertEquals(BANK, crypto.reveal(reads.findByAccountCode(owner).orElseThrow(), owner));
        var row = rows(owner).getFirst();
        assertEquals(java.util.Set.of("id", "account_id", "key_version", "nonce", "ciphertext", "updated_at"), row.keySet());
        String stored = row.values().toString();
        for (String clear : List.of(BANK.bankCode(), BANK.accountNumber(), BANK.accountHolder())) assertFalse(stored.contains(clear));
        var changed = new BankAccount("LOCAL SECOND", "000987", "LOCAL SECOND HOLDER");
        writes.save(owner, crypto.protect(changed, owner), NOW.plusSeconds(1));
        assertEquals(1, rows(owner).size()); assertEquals(row.get("id"), rows(owner).getFirst().get("id"));
        assertEquals(changed, crypto.reveal(reads.findByAccountCode(owner).orElseThrow(), owner));
        assertTrue(reads.findByAccountCode(owner()).isEmpty());
    }

    /** NOT NULL/CHECK/FK/UNIQUE bảo vệ cả khi bỏ qua application; mỗi lượt test tự rollback. */
    @ParameterizedTest @CsvSource({"version,0,23514,chk_bank_account_key_version", "nonce,bad,23514,chk_bank_account_nonce",
            "ciphertext,bad,23514,chk_bank_account_ciphertext", "updatedAt,infinity,23514,chk_bank_account_updated_at",
            "owner,-1,23503,fk_bank_account_owner"})
    void databaseRejectsInvalidEnvelope(String field, String value, String state, String constraint) {
        var params = fixture(newAccount());
        params.addValue(field, field.equals("owner") || field.equals("version") ? Long.parseLong(value) : value);
        var failure = assertThrows(SensitiveSqlFailure.class, () -> insert(params));
        assertEquals(state, failure.sqlState()); assertEquals(constraint, failure.constraint());
        assertNull(failure.getCause());
    }
    @Test void databaseRejectsSecondBankRowForOneOwner() {
        var params = fixture(newAccount()); insert(params);
        var failure = assertThrows(SensitiveSqlFailure.class, () -> insert(params));
        assertEquals("23505", failure.sqlState()); assertEquals("uq_bank_account_owner", failure.constraint());
    }

    /** Ghi không được tự commit khi caller chưa mở giao dịch. */
    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void requiresTransactionAndRollsBackWithCaller() {
        String owner = owner(); var sealed = crypto.protect(BANK, owner);
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class, () -> writes.save(owner, sealed, NOW));
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            writes.save(owner, sealed, NOW); status.setRollbackOnly();
        });
        assertTrue(reads.findByAccountCode(owner).isEmpty());
    }

    /** Hai connection đăng ký lần đầu đồng thời: không trùng hàng, không trộn thông tin ngân hàng. */
    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void simultaneousFirstUpdatesKeepOneWholeAccount() throws Exception {
        String owner = owner();
        var other = new BankAccount("LOCAL OTHER BANK", "000999", "LOCAL OTHER HOLDER");
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> updateInTransaction(owner, BANK, ready, start));
            var second = pool.submit(() -> updateInTransaction(owner, other, ready, start));
            try { assertTrue(ready.await(10, TimeUnit.SECONDS)); } finally { start.countDown(); }
            assertEquals(BANK, first.get(20, TimeUnit.SECONDS)); assertEquals(other, second.get(20, TimeUnit.SECONDS));
        }
        assertEquals(1, rows(owner).size());
        assertTrue(List.of(BANK, other).contains(crypto.reveal(reads.findByAccountCode(owner).orElseThrow(), owner)));
    }

    /** Log SQL thật và JDBC TRACE không lộ dữ liệu/phong bì, cả đường thành công và lỗi constraint. */
    @Test void redactsSqlAndConstraintFailures() {
        String owner = owner(); var sealed = crypto.protect(BANK, owner);
        var root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        var binds = (Logger) LoggerFactory.getLogger("org.springframework.jdbc.core.StatementCreatorUtils");
        Level previous = binds.getLevel();
        var logs = new ListAppender<ILoggingEvent>(); logs.setContext(root.getLoggerContext()); logs.start(); root.addAppender(logs);
        binds.setLevel(Level.TRACE);
        try {
            writes.save(owner, sealed, NOW); assertTrue(reads.findByAccountCode(owner).isPresent());
            var bad = new ProtectedBankAccount(1, "PRIVATE INVALID NONCE", sealed.ciphertextBase64());
            var failure = assertThrows(SensitiveSqlFailure.class, () -> writes.save(owner, bad, NOW));
            assertEquals("23514", failure.sqlState()); assertEquals("chk_bank_account_nonce", failure.constraint());
            assertNull(failure.getCause()); assertEquals(0, failure.getSuppressed().length);
            for (var event : logs.list) {
                String content = event.getFormattedMessage();
                if (event.getThrowableProxy() != null) content += ThrowableProxyUtil.asString(event.getThrowableProxy());
                for (String secret : List.of(BANK.accountNumber(), BANK.accountHolder(), BANK.bankCode(),
                        sealed.ciphertextBase64(), sealed.nonceBase64(), "PRIVATE INVALID NONCE")) {
                    assertFalse(content.contains(secret), "Bank information leaked to logs.");
                }
            }
            var p6 = logs.list.stream().filter(e -> e.getLoggerName().equals("p6spy")
                    && e.getFormattedMessage().contains("identity.adapter.out.persistence.BankAccount")).toList();
            if (environment.acceptsProfiles(Profiles.of("sql-log"))) {
                assertFalse(p6.isEmpty(), "Must observe real SQL through P6Spy.");
                for (var event : p6) assertTrue(event.getFormattedMessage().contains("[REDACTED sensitive SQL]"));
            } else assertTrue(p6.isEmpty());
        } finally { binds.setLevel(previous); root.detachAppender(logs); logs.stop(); }
    }
    private BankAccount updateInTransaction(String owner, BankAccount bank, CountDownLatch ready, CountDownLatch start) {
        var tx = new TransactionTemplate(transactions); tx.setTimeout(15);
        return tx.execute(status -> {
            // Force a connection before releasing both contenders.
            jdbc.getJdbcTemplate().execute("SELECT 1"); ready.countDown();
            try { assertTrue(start.await(10, TimeUnit.SECONDS)); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new AssertionError(error); }
            writes.save(owner, crypto.protect(bank, owner), NOW);
            return crypto.reveal(reads.findByAccountCode(owner).orElseThrow(), owner);
        });
    }
    private String owner() { var params = accountParameters(); insertAccount(params); return (String) params.getValue("code"); }
    private List<Map<String, Object>> rows(String owner) {
        return SensitiveSql.execute(() -> jdbc.queryForList(sqlLoader.load("sql/identity/read_bank_account_for_test.sql"), Map.of("accountCode", owner)));
    }
    private MapSqlParameterSource fixture(long owner) {
        return new MapSqlParameterSource().addValue("owner", owner).addValue("version", 1)
                .addValue("nonce", "AAAAAAAAAAAAAAAA").addValue("ciphertext", "A".repeat(44)).addValue("updatedAt", NOW.toString());
    }
    private void insert(MapSqlParameterSource params) {
        SensitiveSql.execute(() -> jdbc.update(sqlLoader.load("sql/identity/insert_bank_account_for_test.sql"), params));
    }
}
