package com.carrental.vehicle.application.view;

/** Thông tin hiển thị hiện tại và liên kết chi nhánh, không chứa giá hoặc thông tin sở hữu. */
public record VehicleDisplayDetail(String code, String make, String model, Long branchId) { }
