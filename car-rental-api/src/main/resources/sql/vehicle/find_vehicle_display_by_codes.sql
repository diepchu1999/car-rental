-- BR-808: đọc cả xe đã ngừng hoạt động để hiển thị báo giá hoặc đơn lịch sử.
SELECT code, make, model, branch_id
FROM vehicle.vehicle
WHERE code IN (:codes);
