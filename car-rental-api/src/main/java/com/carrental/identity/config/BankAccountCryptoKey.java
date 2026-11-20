package com.carrental.identity.config;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/** Khoá riêng AES-256-GCM cho ngân hàng; không chứa giá trị mặc định hoặc tự sinh lúc restart. */
public final class BankAccountCryptoKey {
    private final int version;
    private final SecretKey key;
    public BankAccountCryptoKey(int version, byte[] key) {
        if (version <= 0 || key == null || key.length != 32) throw new IllegalArgumentException("Invalid bank encryption key.");
        this.version = version; this.key = new SecretKeySpec(key, "AES");
    }
    public int version() { return version; }
    public SecretKey key() { return key; }
    @Override public String toString() { return "BankAccountCryptoKey[redacted]"; }
}
