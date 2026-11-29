package com.carrental.identity.api;

/** Mã hoá do identity sở hữu. Payment chỉ giữ bản sao ciphertext của thông tin đã trả cho kế toán. */
public record RefundBankAccountRef(String bankCode, String accountNumber, String accountHolder,
        int keyVersion, String nonceBase64, String ciphertextBase64) {
    @Override public String toString() { return "RefundBankAccountRef[REDACTED]"; }
}
