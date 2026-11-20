package com.carrental.identity.adapter.out.crypto;

import com.carrental.identity.config.BankAccountCryptoKey;
import com.carrental.identity.domain.BankAccount;
import com.carrental.identity.domain.ProtectedBankAccount;
import org.junit.jupiter.api.Test;
import java.util.Base64;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class AesGcmBankAccountCryptoAdapterTest {
    private static final String OWNER = "TK-SELF01";
    private static final BankAccount BANK = new BankAccount("LOCAL TEST", "0000123ABC", "NGUYỄN VĂN THỬ");
    private final AesGcmBankAccountCryptoAdapter crypto = new AesGcmBankAccountCryptoAdapter(new BankAccountCryptoKey(1, new byte[32]));

    /** Ciphertext khác mỗi lần nhưng nội dung và số 0 đầu được giữ nguyên. */
    @Test void roundTripsWithFreshNonceAndAuthenticatedOwner() {
        var first = crypto.protect(BANK, OWNER); var second = crypto.protect(BANK, OWNER);
        assertEquals(BANK, crypto.reveal(first, OWNER));
        assertEquals(BANK, crypto.reveal(second, OWNER));
        assertNotEquals(first.nonceBase64(), second.nonceBase64());
        assertNotEquals(first.ciphertextBase64(), second.ciphertextBase64());
        assertEquals(12, Base64.getDecoder().decode(first.nonceBase64()).length);
    }

    /** Tráo chủ, sửa bản mã/nonce, đổi phiên bản hoặc khoá đều bị chặn với lỗi không giữ cause. */
    @Test void rejectsTamperedEnvelopeAndWrongKeyWithoutSensitiveCause() {
        var sealed = crypto.protect(BANK, OWNER);
        safeFailure(() -> crypto.reveal(sealed, "TK-OTHER1"));
        safeFailure(() -> crypto.reveal(new ProtectedBankAccount(2, sealed.nonceBase64(), sealed.ciphertextBase64()), OWNER));
        byte[] changed = Base64.getDecoder().decode(sealed.ciphertextBase64()); changed[0] ^= 1;
        safeFailure(() -> crypto.reveal(new ProtectedBankAccount(1, sealed.nonceBase64(), Base64.getEncoder().encodeToString(changed)), OWNER));
        safeFailure(() -> crypto.reveal(new ProtectedBankAccount(1, "PRIVATE BAD NONCE", sealed.ciphertextBase64()), OWNER));
        safeFailure(() -> crypto.reveal(new ProtectedBankAccount(1, sealed.nonceBase64(), "PRIVATE BAD CIPHER"), OWNER));
        byte[] another = new byte[32]; another[0] = 1;
        var other = new AesGcmBankAccountCryptoAdapter(new BankAccountCryptoKey(1, another));
        safeFailure(() -> other.reveal(sealed, OWNER));
    }

    /** Bean dùng chung giữa request; Cipher không chia sẻ trạng thái giữa thread. */
    @Test void supportsParallelRequests() throws Exception {
        try (var pool = Executors.newFixedThreadPool(4)) {
            var results = pool.invokeAll(IntStream.range(0, 24).<java.util.concurrent.Callable<ProtectedBankAccount>>mapToObj(
                    i -> () -> crypto.protect(BANK, OWNER)).toList());
            var nonces = new java.util.HashSet<String>();
            for (var result : results) {
                var sealed = result.get(); assertTrue(nonces.add(sealed.nonceBase64()));
                assertEquals(BANK, crypto.reveal(sealed, OWNER));
            }
        }
    }
    private static void safeFailure(org.junit.jupiter.api.function.Executable work) {
        var error = assertThrows(IllegalStateException.class, work);
        assertEquals("Bank account cryptographic operation failed.", error.getMessage());
        assertNull(error.getCause()); assertEquals(0, error.getSuppressed().length);
    }
}
