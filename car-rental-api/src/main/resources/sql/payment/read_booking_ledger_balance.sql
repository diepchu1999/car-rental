-- Các tổng riêng tránh nhân bản số tiền khi JOIN nhiều receipt với nhiều refund.
-- Refund completion không làm giảm nghĩa vụ đã ghi: không bao giờ hoàn lại lần nữa phần đó.
SELECT (SELECT coalesce(sum(amount), 0) FROM payment.receipt WHERE booking_code = :booking) AS received,
       (SELECT coalesce(sum(amount), 0) FROM payment.refund_due WHERE booking_code = :booking) AS refund_due,
       NOT EXISTS (
           SELECT 1 FROM payment.receipt WHERE booking_code = :booking
             AND (customer_account_code <> :customer OR branch_code <> :branch)
           UNION ALL
           SELECT 1 FROM payment.refund_due WHERE booking_code = :booking
             AND (customer_account_code <> :customer OR branch_code <> :branch)
       ) AS consistent_context
