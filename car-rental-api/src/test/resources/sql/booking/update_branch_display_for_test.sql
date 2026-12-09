-- BR-808: mô phỏng đổi tên và địa chỉ của nơi nhận đã ghi trên đơn.
UPDATE branch.branch SET name = :name, address = :address WHERE code = :code;
