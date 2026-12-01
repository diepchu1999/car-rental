package com.carrental.pricing.application.view;

import com.carrental.branch.api.BranchDisplayRef;
import com.carrental.vehicle.api.VehicleDisplayRef;

/** Báo giá đã lưu kèm xe và chi nhánh hiện tại (BR-808, ADR-0014). */
public record QuoteDisplay(QuoteDetail quote, VehicleDisplayRef vehicle, BranchDisplayRef branch) { }
