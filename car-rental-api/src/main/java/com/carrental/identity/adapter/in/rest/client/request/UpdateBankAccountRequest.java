package com.carrental.identity.adapter.in.rest.client.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** BR-214: không có trường chủ tài khoản; không dùng Bean Validation để tránh rejectedValue nhạy cảm. */
@Schema(requiredProperties = {"bankCode", "accountNumber", "accountHolder"})
public record UpdateBankAccountRequest(String bankCode, String accountNumber, String accountHolder) {
    @Override public String toString() { return "UpdateBankAccountRequest[redacted]"; }
}
