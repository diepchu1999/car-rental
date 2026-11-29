-- BR-103/238/239: hàng chờ gồm cả đã báo chuyển, miễn đơn còn xác nhận được.
SELECT code, branch_code, deposit, deposit_declared_at, hold_expires_at, created_at
FROM booking.booking
WHERE status = 'PENDING_PAYMENT' AND hold_expires_at > :asOf AND company_bank_code IS NOT NULL
  AND (CAST(:afterTime AS timestamptz) IS NULL
       OR (created_at, code COLLATE "C") >
          (CAST(:afterTime AS timestamptz), CAST(:afterCode AS text) COLLATE "C"))
ORDER BY created_at, code COLLATE "C"
LIMIT :fetchLimit
