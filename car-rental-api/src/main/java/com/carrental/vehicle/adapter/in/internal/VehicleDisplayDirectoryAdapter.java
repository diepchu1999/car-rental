package com.carrental.vehicle.adapter.in.internal;

import com.carrental.vehicle.api.VehicleDisplayDirectory;
import com.carrental.vehicle.api.VehicleDisplayRef;
import com.carrental.vehicle.application.port.in.FindVehicleDisplayUseCase;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Ánh xạ bản chiếu BR-808 qua cổng nội bộ vehicle (ADR-0008). */
@Component
class VehicleDisplayDirectoryAdapter implements VehicleDisplayDirectory {
    private final FindVehicleDisplayUseCase display;

    /** Gọi use case chỉ đọc qua proxy Spring. */
    VehicleDisplayDirectoryAdapter(FindVehicleDisplayUseCase display) { this.display = display; }

    /** Trả kết quả theo mã nghiệp vụ để module gọi ghép cả trang. */
    @Override
    public Map<String, VehicleDisplayRef> findByCodes(Set<String> codes) {
        return display.findByCodes(codes).stream().collect(Collectors.toUnmodifiableMap(
                detail -> detail.code(),
                detail -> new VehicleDisplayRef(detail.code(), detail.make(), detail.model(), detail.branchId())));
    }
}
