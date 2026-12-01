package com.carrental.vehicle.application.port.in;

import com.carrental.vehicle.application.view.VehicleDisplayDetail;
import java.util.List;
import java.util.Set;

/** Đọc thuộc tính hiển thị BR-808 của các xe trong cùng một lô. */
public interface FindVehicleDisplayUseCase {
    /** Giữ xe ngừng hoạt động trong kết quả nếu bản ghi còn tồn tại. */
    List<VehicleDisplayDetail> findByCodes(Set<String> codes);
}
