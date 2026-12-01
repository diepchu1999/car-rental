package com.carrental.shared.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** Tên hiển thị của xe theo BR-808, không chứa ID chi nhánh hoặc loại sở hữu. */
@Schema(requiredProperties = {"code", "make", "model"})
public record VehicleDisplayResponse(String code, @Schema(nullable = true) String make,
        @Schema(nullable = true) String model) { }
