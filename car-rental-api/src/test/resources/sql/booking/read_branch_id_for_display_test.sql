-- Chỉ lấy ID của chi nhánh fixture để kiểm thay đổi liên kết hiện tại của xe.
SELECT id FROM branch.branch WHERE code = :code;
