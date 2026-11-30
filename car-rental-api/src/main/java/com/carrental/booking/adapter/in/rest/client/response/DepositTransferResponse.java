package com.carrental.booking.adapter.in.rest.client.response;

/** BR-240: hướng dẫn chuyển cọc từ snapshot; không có trạng thái đã nhận tiền hoặc thời lượng cấu hình. */
public record DepositTransferResponse(String bankCode, String accountNumber, String accountHolder, long amount, String content) {
    @Override public String toString() { return "DepositTransferResponse[REDACTED]"; }
}
