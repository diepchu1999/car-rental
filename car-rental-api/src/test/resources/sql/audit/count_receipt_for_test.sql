-- Đọc kiểm chứng chéo schema chỉ trong test; production audit không đọc payment.
SELECT count(*) FROM payment.receipt WHERE booking_code = :booking;
