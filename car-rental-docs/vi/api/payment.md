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

## Chuẩn bị chuyển khoản hoàn

`POST /api/v1/admin/refunds/{code}/destination-snapshots` dùng mã **khoản phải hoàn** `TT-<yymm>-<8>`.
Token `admin-web` phải có vai `ACCOUNTANT` hoặc `ADMIN`. Request không có body. HTTP **201** trả
`destinationReference`, `refundCode`, `amount`, `bankCode`, `accountNumber` và `accountHolder`.
Response có `Cache-Control: no-store`. Thông tin tài khoản dùng để kế toán chuyển khoản thủ công.

Hệ thống lưu mã tham chiếu cùng bản sao mã hoá của **đúng** dữ liệu vừa hiển thị. Nếu chưa chuyển và
cần lấy tài khoản hiện tại, gọi lại. Nếu đã chuyển, giữ mã tham chiếu của tài khoản đã dùng, kể cả khi
khách đổi tài khoản sau đó. Mỗi mã chỉ dùng được cho khoản phải hoàn đã tạo nó.

Theo BR-214, mỗi lần mở thành công ghi một sự kiện `BANK_ACCOUNT_VIEWED`, kể cả khi lặp
`X-Request-Id`. Nhật ký giữ mã người xem, mã khách, mã khoản phải hoàn, mã truy vết và thời điểm.
Bản sao và nhật ký cùng commit trước khi API trả thông tin tài khoản. Khi ghi audit thất bại,
API trả **500** `INTERNAL_ERROR` với `data: null` và bản sao được hoàn tác.

## Đánh dấu đã hoàn

`POST /api/v1/admin/refunds/{code}/completions` nhận header `Idempotency-Key` và body sau.

```json
{
  "destinationReference": "d6a26765-e127-4ac0-af93-2ba39846e06a"
}
```

Sau khi đối chiếu khoản thực tế đã chuyển, dùng tham chiếu từ bước chuẩn bị tương ứng. Số tiền lấy từ
khoản phải hoàn. Hệ thống chép bản sao mã hoá vào bản ghi hoàn thành và ghi audit trong cùng giao dịch
(BR-213, BR-215, ADR-0011). Chỉ có một bản ghi hoàn thành cho một khoản phải hoàn. Endpoint ghi nhận kết quả
chuyển tay, không gửi lệnh tới ngân hàng.

HTTP **201** trả `code` của khoản đã hoàn, `refundCode` của khoản phải hoàn, `amount`, `completedAt`
và `status: "COMPLETED"`. Phát lại cùng người ghi, key và nội dung trong 24 giờ trả lại **201 và cùng
kết quả**. Response hoàn thành không có dữ liệu ngân hàng.

| HTTP | Mã lỗi | Trường hợp |
|---|---|---|
| 400 | `INVALID_REQUEST` | Thiếu key, mã tham chiếu sai định dạng, không tồn tại hoặc thuộc khoản khác |
| 401 | `UNAUTHENTICATED` | Thiếu token hợp lệ |
| 403 | `ACCESS_DENIED` | Sai vai hoặc audience |
| 404 | `REFUND_NOT_FOUND` | Mã khoản phải hoàn không tồn tại |
| 409 | `IDEMPOTENCY_KEY_REUSED` | Key của cùng người ghi còn hạn và nội dung khác |
| 409 | `REFUND_ALREADY_COMPLETED` | Khoản đã hoàn, yêu cầu hiện tại không phải lượt phát lại hợp lệ |
| 422 | `BANK_ACCOUNT_REQUIRED` | Khách chưa đăng ký tài khoản ngân hàng |

Postman **Part 5.1** dùng khoản phải hoàn còn chờ của khách đã lưu ngân hàng. Request 05 của
**Part 5.2 → C** lưu mã khoản vừa tạo vào `t10cRefundCode` khi bật **Keep variable values**.
Có thể đặt biến này ở **Variables** của collection để dùng khoản còn chờ khác.
Chạy A bằng ACCOUNTANT, B bằng BRANCH_STAFF.
Chọn 1 iteration và bật **Keep variable values**. Folder A mở đích chuyển hai lần, giữ tham chiếu
lần đầu để đánh dấu hoàn. Đối chiếu hai biến `t10cFirstBankViewRequestId` và
`t10cSecondBankViewRequestId` với hai dòng `BANK_ACCOUNT_VIEWED` của cùng khoản phải hoàn.
Dùng một mã khoản phải hoàn mới nếu chạy lại cả hai folder.

## Hàng chờ khoản phải hoàn

`GET /api/v1/admin/refunds/pending` dành cho `ACCOUNTANT` và `ADMIN` có token `admin-web`
(BR-215, BR-803). Danh sách gồm khoản chưa có bản ghi hoàn thành, kể cả quá hạn, lịch lễ chưa đủ
hoặc khách chưa đăng ký ngân hàng. Hạn hoàn được đọc từ bản ghi lúc phát sinh.

Mỗi dòng có `code` của khoản phải hoàn, `bookingCode`, `branchCode`, `amount` (VND), `reason`,
`createdAt`, `dueAt` và `calendarIncomplete`. Thứ tự là `dueAt` tăng dần, sau đó theo mã khoản phải
hoàn. Để xem tài khoản đích, dùng thao tác chuẩn bị chuyển ở trên.

Tham số, response và lỗi phân trang giống [hàng chờ xác nhận cọc](booking.md#hàng-chờ-xác-nhận-cọc).
Mỗi hàng chờ có cursor riêng, dùng với chính tài khoản đã lấy cursor.

Nghiệm thu local bằng **Part 5.2** trong [collection Task 10](../../../postman/task-10-payment.postman_collection.json).
Chạy riêng A → D với ADMIN, CUSTOMER, ACCOUNTANT, BRANCH_STAFF. CUSTOMER đã consent, đủ giấy tờ,
có tài khoản ngân hàng và chưa có đơn chờ. C dùng cursor để tìm đơn đã báo chuyển, ghi thừa
50 VND trên đơn thử, rồi kiểm đơn rời hàng chờ cọc và có khoản mới trong hàng chờ hoàn.
