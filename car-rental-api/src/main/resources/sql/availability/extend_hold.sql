-- BR-238: một UPDATE kiểm lại đủ điều kiện sau khi chờ khoá dòng; không đổi khoảng thuê/đệm.
UPDATE availability.reservation
SET hold_expires_at = :holdExpiresAt, hold_extended_at = :declaredAt
WHERE code = :code AND kind = 'RENTAL' AND status = 'HELD'
  AND hold_extended_at IS NULL
  AND created_at <= :declaredAt AND hold_expires_at > :declaredAt
RETURNING hold_expires_at;
