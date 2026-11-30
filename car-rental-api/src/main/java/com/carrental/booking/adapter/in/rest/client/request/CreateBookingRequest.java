package com.carrental.booking.adapter.in.rest.client.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** BR-122: khách chỉ chọn báo giá; giá, chủ, cọc và hạn giữ chỗ do hệ thống quyết định. */
@Schema(requiredProperties = {"quoteCode"})
public record CreateBookingRequest(String quoteCode) { }
