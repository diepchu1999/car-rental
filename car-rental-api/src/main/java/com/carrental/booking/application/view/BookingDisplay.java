package com.carrental.booking.application.view;

import com.carrental.branch.api.BranchDisplayRef;
import com.carrental.vehicle.api.VehicleDisplayRef;

/** Dữ liệu đã lưu của đơn kèm thông tin hiện tại để hiển thị (BR-808). */
public record BookingDisplay<T>(T booking, VehicleDisplayRef vehicle, BranchDisplayRef branch) { }
