package com.carrental.identity.adapter.in.rest.client.request;

/** BR-214: không có trường chủ tài khoản; không dùng Bean Validation để tránh rejectedValue nhạy cảm. */
public record UpdateBankAccountRequest(String bankCode, String accountNumber, String accountHolder) {
    @Override public String toString() { return "UpdateBankAccountRequest[redacted]"; }
}
