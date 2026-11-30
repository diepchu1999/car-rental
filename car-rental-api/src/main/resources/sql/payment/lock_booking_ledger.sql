-- BR-239: serialise receipt + tổng tiền + refund cho một đơn tới outer commit.
-- Hash namespace payment riêng; va chạm hash chỉ tuần tự hoá thêm, không làm mất tính đúng.
-- Booking luôn khoá đơn trước payment, payment không gọi ngược booking hoặc availability.
SELECT pg_advisory_xact_lock(hashtextextended('payment.booking-ledger:' || :booking, 0))
