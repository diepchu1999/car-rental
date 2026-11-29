package com.carrental.payment.adapter.in.rest.admin.request;

/** Body đánh dấu đã hoàn, chỉ nhận tham chiếu bản sao đã chuẩn bị. */
public record CompleteRefundRequest(String destinationReference) {
    @Override public String toString() { return "CompleteRefundRequest[REDACTED]"; }
}
