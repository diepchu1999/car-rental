package com.carrental.shared.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** Nơi nhận xe theo BR-808, đọc tên và địa chỉ hiện tại của chi nhánh. */
@Schema(requiredProperties = {"code", "name", "address"})
public record BranchDisplayResponse(String code, String name, String address) { }
