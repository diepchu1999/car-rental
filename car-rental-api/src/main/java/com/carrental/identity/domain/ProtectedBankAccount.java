package com.carrental.identity.domain;

import java.util.Objects;

/** Phong bì AES-GCM cho toàn bộ ba trường ngân hàng, không chứa giá trị rõ. */
public record ProtectedBankAccount(int keyVersion, String nonceBase64, String ciphertextBase64) {
    public ProtectedBankAccount {
        if (keyVersion <= 0) throw new IllegalArgumentException("Invalid bank key version.");
        Objects.requireNonNull(nonceBase64, "Bank nonce is required.");
        Objects.requireNonNull(ciphertextBase64, "Bank ciphertext is required.");
    }
    @Override public String toString() { return "ProtectedBankAccount[redacted]"; }
}
