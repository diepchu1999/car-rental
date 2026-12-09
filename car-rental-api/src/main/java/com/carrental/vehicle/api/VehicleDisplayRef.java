package com.carrental.vehicle.api;

/**
 * Mã, hãng và dòng hiện tại của xe theo BR-808.
 * branchId chỉ dùng nội bộ để tìm chi nhánh của báo giá, null nếu xe chưa gắn chi nhánh.
 */
public record VehicleDisplayRef(String code, String make, String model, Long branchId) { }
