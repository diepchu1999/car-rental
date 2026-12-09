-- BR-808: mô phỏng cập nhật danh mục sau khi báo giá và đơn đã commit.
UPDATE vehicle.vehicle SET model = :model, branch_id = :branchId, status = 'INACTIVE' WHERE code = :code;
