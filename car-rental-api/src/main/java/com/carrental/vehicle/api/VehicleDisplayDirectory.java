package com.carrental.vehicle.api;

import java.util.Map;
import java.util.Set;

/** Cổng chỉ đọc thông tin hiển thị của xe theo BR-808, kể cả khi xe đã ngừng hoạt động. */
public interface VehicleDisplayDirectory {
    /** Đọc một lô theo mã nghiệp vụ. Chỉ trả các xe tìm thấy và truyền lỗi đọc cho bên gọi. */
    Map<String, VehicleDisplayRef> findByCodes(Set<String> codes);
}
