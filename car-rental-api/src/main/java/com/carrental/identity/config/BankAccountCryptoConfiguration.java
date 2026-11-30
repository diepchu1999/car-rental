package com.carrental.identity.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

/** BR-214: fail-fast an toàn, không để binder/placeholder in secret vào lỗi khởi động. */
@Configuration(proxyBeanMethods = false)
class BankAccountCryptoConfiguration {
    private static final String PREFIX = "car-rental.identity.bank-account.crypto.";
    @Bean
    BankAccountCryptoKey bankAccountCryptoKey(Environment environment, DocumentCryptoKeys documents) {
        byte[] key = null;
        try {
            int version = Integer.parseInt(environment.getRequiredProperty(PREFIX + "key-version"));
            String encoded = environment.getRequiredProperty(PREFIX + "encryption-key");
            key = Base64.getDecoder().decode(encoded);
            if (!Base64.getEncoder().encodeToString(key).equals(encoded)
                    || MessageDigest.isEqual(key, documents.encryptionKey().getEncoded())
                    || MessageDigest.isEqual(key, documents.hashKey().getEncoded())) {
                throw new IllegalArgumentException();
            }
            return new BankAccountCryptoKey(version, key);
        } catch (RuntimeException invalid) {
            throw new IllegalStateException("Invalid car-rental.identity.bank-account.crypto configuration: "
                    + "positive key-version and a separate Base64 32-byte encryption-key are required.");
        } finally { if (key != null) Arrays.fill(key, (byte) 0); }
    }
}
