package com.carrental.vehicle.application.service;

import com.carrental.vehicle.application.port.in.FindVehicleDisplayUseCase;
import com.carrental.vehicle.application.port.out.ReadVehiclePort;
import com.carrental.vehicle.application.view.VehicleDisplayDetail;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đọc dữ liệu hiển thị cho lịch sử báo giá và đơn theo BR-808. */
@Service
class VehicleDisplayQueryService implements FindVehicleDisplayUseCase {
    private final ReadVehiclePort reads;

    /** Đọc bằng cổng của chính module vehicle. */
    VehicleDisplayQueryService(ReadVehiclePort reads) { this.reads = reads; }

    /** Chỉ đọc các mã được yêu cầu, bỏ truy vấn nếu không có mã. */
    @Override
    @Transactional(readOnly = true)
    public List<VehicleDisplayDetail> findByCodes(Set<String> codes) {
        return codes.isEmpty() ? List.of() : reads.findDisplayByCodes(codes);
    }
}
