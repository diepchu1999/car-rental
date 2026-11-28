# API thanh toán

## Kế toán ghi khoản đã nhận

`POST /api/v1/admin/bookings/{code}/receipts` ghi một khoản tiền từ sao kê ngân hàng (BR-213, BR-217, BR-239).
`{code}` là mã đơn `DT-<yymm>-<6>`. Dùng token `admin-web` và header `Idempotency-Key`.
`ACCOUNTANT` và `ADMIN` được ghi ở mọi chi nhánh. `BRANCH_MANAGER` chỉ được ghi cho chi nhánh của mình,
phải nhập `overrideReason`. Hệ thống ghi audit với vai được thay là `ACCOUNTANT`.

```json
{
  "amount": 330000,
  "bankTransactionReference": "LOCAL-STATEMENT-0001"
}
```

`amount` là số nguyên VND dương đã nhận. `bankTransactionReference` bắt buộc và duy nhất theo tài khoản
ngân hàng công ty đã đóng băng trên đơn. `overrideReason` chỉ dùng cho `BRANCH_MANAGER`. Mã tài khoản
kế toán, chủ đơn, chi nhánh và tài khoản công ty đều do hệ thống xác định.

```json
{
  "success": true,
  "data": {
    "code": "TT-2611-ABCD1234",
    "bookingCode": "DT-2611-ABC123",
    "amount": 330000,
    "recordedAt": "2026-11-29T03:00:00Z"
  },
  "error": null
}
```

HTTP **201** trả bản ghi bất biến. Trong 24 giờ, cùng người gọi, cùng key và nội dung nhận lại
HTTP 201 và cùng kết quả. Sổ tiền và audit chỉ ghi một lần. Mỗi request có `X-Request-Id`.
Đọc trạng thái hiện tại của khách qua `GET /api/v1/client/bookings/{code}`.

- Còn hạn, nhận thiếu cọc thì đơn vẫn `PENDING_PAYMENT`. Đủ cọc thì đơn và khoá lịch cùng
  thành `CONFIRMED`, cọc là `PAID`. Phần thừa thành khoản phải hoàn.
- Mốc để xét hạn là `recordedAt` do máy chủ lấy sau khi khoá đơn. Từ đúng hạn trở đi,
  nếu đơn còn chờ thì huỷ, nhả chỗ và ghi khoản phải hoàn cho toàn bộ tiền còn phải hoàn.
- Đơn đã huỷ vẫn ghi khoản thu, toàn bộ khoản mới thành khoản phải hoàn. Đơn vẫn `CANCELLED`.
- Hệ thống lưu khoản phải hoàn cả khi khách chưa đăng ký ngân hàng, cùng hạn theo BR-215.
  Khoản thu, audit, trạng thái đơn, khoản phải hoàn và thay đổi lịch cùng một giao dịch.

| HTTP | Mã lỗi | Trường hợp |
|---|---|---|
| 400 | `INVALID_REQUEST` | Thiếu key, số tiền hoặc tham chiếu không hợp lệ, hoặc gửi lý do khi không ghi thay |
| 401 | `UNAUTHENTICATED` | Thiếu token hợp lệ |
| 403 | `ACCESS_DENIED` | Sai vai, token khác audience, hoặc quản lý ghi ngoài chi nhánh |
| 404 | `BOOKING_NOT_FOUND` | Không có mã đơn |
| 409 | `IDEMPOTENCY_KEY_REUSED` | Cùng người và key còn hạn, nội dung khác |
| 409 | `PAYMENT_TRANSACTION_ALREADY_RECORDED` | Tham chiếu giao dịch đã dùng cho tài khoản công ty trên đơn |
| 422 | `PAYMENT_OVERRIDE_REASON_REQUIRED` | Quản lý ghi thay thiếu lý do |
| 422 | `BOOKING_INVALID_STATUS_TRANSITION` | Đơn cũ thiếu bản sao điều kiện thanh toán |

Nghiệm thu local bằng collection
[`task-10-payment`](../../../postman/task-10-payment.postman_collection.json), folder **Part 4.3**.
Chạy riêng A → G theo vai, một iteration, bật **Keep variable values**. B, D và F dùng cùng CUSTOMER
đã consent và có giấy tờ hợp lệ. B cần khách không có đơn chờ. C và E dùng ACCOUNTANT.
Các bài kiểm tra tích hợp PostgreSQL đối chiếu khoản phải hoàn và hai trạng thái sau khi ghi.
