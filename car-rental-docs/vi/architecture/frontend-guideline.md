# Frontend Guideline

> Nền: ADR-0010 (tách `customer-web` và `admin-web`).

## 1. Nền tảng
React + TypeScript. Hai ứng dụng riêng ở giai đoạn 1.

| App | Người dùng | Ưu tiên kỹ thuật |
|---|---|---|
| `customer-web` | Khách thuê, phần lớn là người lạ đến từ tìm kiếm | Tải nhanh, SEO, chạy tốt trên mạng di động |
| `admin-web` | Vận hành, kế toán, quản trị | Màn hình dày dữ liệu, bộ lọc nhiều cột |

## 1a. Công cụ — chốt 15/11/2026

| Việc | Chốt |
|---|---|
| Kiểu API | Backend sinh đặc tả OpenAPI bằng **springdoc**; client TypeScript **sinh** từ đặc tả (§3) |
| Build · routing · gọi API | **Vite** · **React Router** · **TanStack Query** |
| Thư viện giao diện | `admin-web`: **Ant Design** — bảng dày dữ liệu, bộ lọc nhiều cột. `customer-web`: **không** dùng Ant Design (nặng cho mạng di động) — dùng **Tailwind CSS + Radix UI**, chọn ngày bằng **`react-day-picker`** (chốt 01/12/2026) |
| Dùng chung giữa hai app | **pnpm workspace**; gói `web-shared/` chứa client API sinh ra, auth, bảng thông báo lỗi tiếng Việt (§4) |
| Ngôn ngữ giao diện | **Chỉ tiếng Việt** ở giai đoạn 1 |

**Chốt thêm 30/11/2026:**
- **Gọi API khi chạy dev qua proxy của Vite** — backend không mở CORS. Keycloak khai báo đúng địa chỉ dev server
  của từng app (redirect URI, web origin), không dùng ký tự đại diện.
- **Bảng thông báo lỗi tiếng Việt giữ đồng bộ bằng test:** mã lỗi nào có trong đặc tả OpenAPI mà chưa có câu
  tiếng Việt thì test frontend đỏ — cùng cách với test đồng bộ bảng mã lỗi ở backend (backend-guideline §5).

## 2. Cấu trúc
```text
src/
├── app/                # routing, provider, layout gốc
├── features/<domain>/  # nhóm theo miền nghiệp vụ
│   ├── api/            # hàm gọi API, dùng kiểu sinh từ OpenAPI
│   ├── components/
│   ├── hooks/
│   └── types.ts
├── shared/             # design system, tiện ích, HTTP client
└── lib/                # auth, cấu hình
```
Miền ở `customer-web`: `search` · `vehicle-detail` · `quote` · `booking` · `payment` · `trips` · `profile`.

## 3. TypeScript
- `strict: true`. Không `any` trong code nghiệp vụ.
- **Kiểu API sinh từ đặc tả OpenAPI của backend, không viết tay.** Viết tay nghĩa là frontend và
  backend sẽ lệch nhau âm thầm, và lỗi chỉ lộ ra ở runtime tại nhà khách hàng.
- Enum từ backend: **xử lý được giá trị lạ**. Backend có thể thêm trạng thái mới (api-guideline §4)
  và giao diện không được vỡ vì điều đó.

## 4. Tích hợp API
- Một HTTP client dùng chung, tự gắn bearer token và làm mới khi hết hạn.
- Bọc `ApiResponse<T>` một lần, không rải kiểm tra `success` khắp nơi.
- Ánh xạ `error.code` sang thông báo tiếng Việt qua **một bảng tập trung**.

### 409 phải được xử lý tử tế
Đây là mã lỗi đặc trưng của sản phẩm. Khi khách bấm đặt và nhận `VEHICLE_NOT_AVAILABLE`, **đừng hiện
"Đã có lỗi xảy ra"**. Nói đúng chuyện đã xảy ra — xe vừa được người khác đặt — và đưa khách trở lại
danh sách với gợi ý xe tương tự cùng khung giờ.

Đây là tình huống **bình thường** của việc phân bổ tài nguyên khan hiếm, không phải sự cố kỹ thuật.

### Đồng hồ đếm ngược cho thời hạn giữ chỗ
Giữ chỗ chỉ có 1 tiếng (BR-103). Màn hình thanh toán phải hiện đồng hồ đếm ngược và xử lý rõ ràng
khi hết hạn — không để khách trả tiền cho một chỗ đã mất.

## 5. Hiển thị giá phải tách dòng
Báo giá trả về bảng chi tiết (api-guideline §7). Giao diện **hiện đúng các dòng đó**: tiền thuê theo
loại ngày, phí tài xế, phí giao xe, **phí bảo hiểm dòng riêng**, giảm giá, tổng.

Gộp thành một con số là đi ngược yêu cầu minh bạch của nghiệp vụ (BR-231, BR-419), và làm mất điểm
bán hàng mạnh nhất — khách không thấy mình được bảo hiểm.

**Cọc và phần còn lại hiện trên đơn, không trên báo giá** (Tech Owner chốt 09/12/2026, sau review Task 12).
Báo giá không có hai số này: tỷ lệ cọc thuộc `booking` (BR-201), `pricing` không biết. Frontend **không tự
tính** 30% (§7) — màn báo giá ghi rõ số cọc hiện sau khi tạo đơn. Tạo đơn chưa thu tiền: khách thấy cọc
và phần còn lại ngay trên màn đơn, và huỷ được đơn chờ trả cọc. Đưa cọc vào báo giá thì `pricing` phải
hỏi `booking`, làm nặng thêm vòng phụ thuộc đã ghi ở module-map §5.

## 6. Auth
Authorization Code + PKCE với Keycloak. Mỗi app là một client riêng với redirect URI riêng — realm local
khai báo đúng địa chỉ dev server của từng app, không dùng ký tự đại diện.

**Token chỉ giữ trong bộ nhớ**, làm mới bằng refresh token; **không** lưu `localStorage` hay `sessionStorage` —
một lỗ XSS là đọc được token.

**Tải lại trang** thì app hỏi Keycloak âm thầm (`check-sso`, `prompt=none`). Keycloak chỉ trả phiên khi
**đúng client đó** đã đăng nhập xong trọn luồng của nó — khách: OTP và đồng ý điều khoản (BR-120/129); nhân
viên: mật khẩu rồi OTP (BR-809) — phiên còn hạn, và tài khoản vẫn còn vai, còn bằng chứng đồng ý. Không thoả
thì Keycloak trả `login_required` và app hiện nút đăng nhập; không gửi SMS nào. Phiên của client này **không**
mở được client kia, kể cả với tài khoản có cả hai vai. Cơ chế nằm ở authenticator
`car-rental-web-client-session` (Task 11).

**Bấm "Đăng nhập"** thì luôn đi đủ các bước của luồng, kể cả khi phiên còn sống — nghĩa là gửi SMS mới,
vẫn trong giới hạn BR-129.

**Đăng xuất** ở một app kết thúc cả phiên Keycloak, nên app kia trên cùng trình duyệt cũng mất phiên ở lần
làm mới token kế tiếp. Theo cơ chế Keycloak, hai **người khác nhau** cũng không đăng nhập được hai app trên
cùng một trình duyệt. Tech Owner chấp nhận cho giai đoạn local (review Task 11, 01/12/2026). Muốn tách hẳn
thì phải dùng hai realm hoặc hai domain Keycloak — quyết trước production, cùng lúc với việc đặt lại thời
hạn phiên (security-guideline, mục token trên mobile).

## 7. Không đặt quy tắc nghiệp vụ ở frontend
Frontend được **hiển thị** quy tắc — ví dụ ẩn nút huỷ khi quá hạn huỷ — nhưng server phải kiểm lại
toàn bộ. Mọi quy tắc chỉ tồn tại ở frontend đều là quy tắc không tồn tại.

## 8. Bản đồ
`customer-web` cần bản đồ để chọn điểm nhận xe và xem xe quanh mình. `admin-web` lát cắt 1 không cần.
**Chốt 01/12/2026 (Tech Owner, trước Task 12):**

| Việc | Chốt | Vì sao |
|---|---|---|
| Thư viện | **Leaflet + react-leaflet** | Khoảng 40 KB nén, tile raster — đủ cho cắm ghim và vẽ vài điểm. MapLibre GL nặng gấp nhiều lần |
| Tile ở local | **Server tile công cộng của OpenStreetMap**, ghi nguồn đúng yêu cầu của OSM | Miễn phí, không cần key |
| Khách nhập vị trí | **Vị trí hiện tại của trình duyệt, hoặc kéo ghim trên bản đồ** | Không cần dịch vụ đổi địa chỉ thành toạ độ |

Địa chỉ tile là **cấu hình**, không đóng cứng trong code — đổi nhà cung cấp chỉ sửa cấu hình.

⚠️ **Trước production phải quyết:**
- **Nhà cung cấp tile.** Chính sách của OSM cấm dùng server tile công cộng cho ứng dụng có lưu lượng thật.
  Ứng viên: MapTiler, Stadia (gói có key), Goong, VietMap (địa chỉ Việt Nam tốt hơn, có phí).
- **Ô tìm theo địa chỉ** — cần thêm một nhà cung cấp geocoding, có phí hoặc giới hạn lượt gọi. Lát cắt 1
  chưa có.
