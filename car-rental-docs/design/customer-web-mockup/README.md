# Mockup `customer-web` — AresOto

Bản thiết kế tham chiếu cho việc làm lại giao diện `customer-web` (frontend-guideline §9). Chief Architect dựng,
Tech Owner duyệt 10/12/2026. Mở bằng double-click, không cần build hay server.

| File | Màn |
|---|---|
| `trang-dau.html` | Trang đầu + ô tìm xe |
| `ket-qua.html` | Kết quả tìm xe + bản đồ chi nhánh |
| `bao-gia.html` | Chi tiết xe + báo giá |
| `don.html` | Đơn đang chờ chuyển cọc + danh sách đơn khác |
| `logo.html` | Logo AresOto — các cỡ, icon ứng dụng, bản trên nền sáng |

**Đây là tham chiếu, không phải bản vẽ đo từng pixel.** Phần bắt buộc nằm ở frontend-guideline §9 (token màu,
chữ, ảnh nền, chiều sâu, logo, quy tắc tương phản). Bố cục, khoảng cách, hiệu ứng nhỏ được làm đẹp hơn.

**Số liệu trong mockup là ví dụ:** tên xe, chi nhánh, giá, phí bảo hiểm, mã đơn, đồng hồ đếm ngược. Code thật
hiện đúng dữ liệu API trả về. Chỗ trong ngoặc vuông (`[Địa chỉ chi nhánh]`, `[Ngân hàng]`…) là dữ liệu API.

**Ô "Ảnh xe" là chỗ trống** — ảnh xe thật cần backend BR-019, chưa làm.

Màn **chưa** có trong mockup: danh sách đơn riêng, giấy tờ, tài khoản ngân hàng, tài khoản, các trạng thái lỗi,
đang tải, rỗng. Làm theo cùng ngôn ngữ thiết kế.

Ảnh nền: `../../brand/background-car.jpg` — nguồn ở frontend-guideline §9.7. Logo: `../../brand/aresoto-logo.svg`.
