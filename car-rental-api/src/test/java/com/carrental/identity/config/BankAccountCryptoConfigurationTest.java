package com.carrental.identity.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import java.util.Arrays;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class BankAccountCryptoConfigurationTest {
    private static final String PREFIX = "car-rental.identity.bank-account.crypto.";
    private static final String KEY = "QEFCQ0RFRkdISUpLTE1OT1BRUlNUVVZXWFlaW1xdXl8=";
    private static final byte[] DOCUMENT_KEY = new byte[32];
    private static final byte[] HASH_KEY = Base64.getDecoder().decode("ICEiIyQlJicoKSorLC0uLzAxMjM0NTY3ODk6Ozw9Pj8=");
    private final BankAccountCryptoConfiguration config = new BankAccountCryptoConfiguration();
    private final DocumentCryptoKeys documents = new DocumentCryptoKeys(1, DOCUMENT_KEY, HASH_KEY);

    @Test void loadsIndependentKeyAndCopiesBytes() {
        var key = config.bankAccountCryptoKey(environment(), documents);
        assertEquals(1, key.version()); assertEquals("AES", key.key().getAlgorithm());
        assertArrayEquals(Base64.getDecoder().decode(KEY), key.key().getEncoded());
        assertEquals("BankAccountCryptoKey[redacted]", key.toString());
        byte[] source = new byte[32]; var defensive = new BankAccountCryptoKey(1, source);
        Arrays.fill(source, (byte) 1); Arrays.fill(defensive.key().getEncoded(), (byte) 2);
        assertArrayEquals(new byte[32], defensive.key().getEncoded());
    }
    @ParameterizedTest @ValueSource(strings = {"key-version", "encryption-key"})
    void rejectsMissingProperty(String name) {
        var env = new MockEnvironment();
        if (!name.equals("key-version")) env.withProperty(PREFIX + "key-version", "1");
        if (!name.equals("encryption-key")) env.withProperty(PREFIX + "encryption-key", KEY);
        safeFailure(env);
    }
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "bad-secret-version", "1.5"})
    void rejectsInvalidVersion(String value) { safeFailure(environment().withProperty(PREFIX + "key-version", value)); }
    @ParameterizedTest @ValueSource(strings = {"bad-secret-key", "AAAA", "${MISSING_BANK_SECRET}", " AAAA"})
    void rejectsInvalidKey(String value) { safeFailure(environment().withProperty(PREFIX + "encryption-key", value)); }
    @Test void rejectsReuseOfEitherDocumentKey() {
        for (byte[] key : new byte[][]{DOCUMENT_KEY, HASH_KEY})
            safeFailure(environment().withProperty(PREFIX + "encryption-key", Base64.getEncoder().encodeToString(key)));
    }
    @Test void rejectsInvalidKeyConstructor() {
        assertThrows(IllegalArgumentException.class, () -> new BankAccountCryptoKey(0, new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> new BankAccountCryptoKey(1, new byte[16]));
        assertThrows(IllegalArgumentException.class, () -> new BankAccountCryptoKey(1, null));
    }
    private static MockEnvironment environment() {
        return new MockEnvironment().withProperty(PREFIX + "key-version", "1").withProperty(PREFIX + "encryption-key", KEY);
    }
    private void safeFailure(MockEnvironment env) {
        var error = assertThrows(IllegalStateException.class, () -> config.bankAccountCryptoKey(env, documents));
        assertNull(error.getCause()); assertEquals(0, error.getSuppressed().length);
        assertFalse(error.getMessage().contains(KEY)); assertFalse(error.getMessage().contains("secret"));
        assertFalse(error.getMessage().contains("MISSING_BANK_SECRET"));
    }
}
