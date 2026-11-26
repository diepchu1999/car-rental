-- Chỉ đọc hạn/cờ, không đọc dữ liệu ngân hàng hoặc tài khoản khách.
SELECT due_at, calendar_incomplete FROM payment.refund_due WHERE id = :id;
