package com.carrental.payment.adapter.in.rest.admin.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body đánh dấu đã hoàn, chỉ nhận tham chiếu bản sao đã chuẩn bị. */
@Schema(requiredProperties = {"destinationReference"})
public record CompleteRefundRequest(String destinationReference) {
    @Override public String toString() { return "CompleteRefundRequest[REDACTED]"; }
}
