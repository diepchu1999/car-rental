-- BR-808, ADR-0008: tên và địa chỉ hiện tại, không đọc schema của đơn.
SELECT code, name, address
FROM branch.branch
WHERE code IN (:codes);
