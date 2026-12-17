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

**Bản đồ sáng** (§9 — giao diện chỉ có sáng, chốt 11/12/2026): tile giữ màu gốc của nhà cung cấp, không lọc màu.
Ghim chi nhánh tự vẽ bằng `divIcon`, nút phóng to/thu nhỏ theo §9.5. Bản HTML duyệt vẽ **sơ đồ minh hoạ**
bằng SVG, còn app thật dùng tile OSM nên trông khác. Muốn chỉnh tông tile cho hợp nền trắng ngà thì đề xuất
trước, và chỉ lọc màu trên lớp tile — ghim và nhãn giữ nguyên màu.

⚠️ **Trước production phải quyết:**
- **Nhà cung cấp tile.** Chính sách của OSM cấm dùng server tile công cộng cho ứng dụng có lưu lượng thật.
  Ứng viên: MapTiler, Stadia (gói có key), Goong, VietMap (địa chỉ Việt Nam tốt hơn, có phí).
- **Ô tìm theo địa chỉ** — cần thêm một nhà cung cấp geocoding, có phí hoặc giới hạn lượt gọi. Lát cắt 1
  chưa có.

## 9. Hệ thống thiết kế `customer-web`
**Chốt 11/12/2026 (Tech Owner duyệt bản HTML tĩnh của Task 12b, Phần 1).** Mục này **thay toàn bộ** hướng chốt
09–10/12/2026: nền tối, xanh dương `#2563EB`, Nunito, ảnh xe làm nền mọi trang, logo khiên 3D. Hướng cũ còn
nguyên trong commit `285fb29` nếu cần tra lại.

**Bản tham chiếu:** `car-rental-docs/design/customer-web-mockup/` — HTML tĩnh, mở `index.html` bằng double-click.
- `index.html`: 40 trạng thái của mọi màn.
- `mobile.html`: khung xem rộng 375px.
- `brand.html`: logo.

Mục này chỉ áp dụng cho `customer-web`; `admin-web` giữ Ant Design (§1a).

**Phong cách:** sáng và chắc chắn.
- Nền trắng ngà như giấy, một màu nhấn petrol, chữ tiêu đề dáng hẹp.
- Giờ nhận và trả xe trình bày như **một tấm vé**.
- Không gradient trang trí, không kính mờ, không quầng sáng, không emoji làm icon.

**Không đưa vào app** những thứ bản HTML chỉ làm cho người duyệt:
- thanh công cụ duyệt ở chân trang;
- ô chọn "Mẫu lý do từ chối" và nút "Dùng hai ảnh mẫu" ở màn giấy tờ;
- tham số `?state=` và `auth=` trên địa chỉ;
- dữ liệu mẫu.

### 9.1 Màu — một giao diện sáng, token theo vai trò
**Component chỉ dùng tên token**, không viết mã màu. Mỗi token là một biến CSS; Tailwind đọc biến qua `@theme inline`.
Ngoại lệ duy nhất là file logo SVG (§9.10).

**Không dùng màu mặc định của Tailwind** (thêm 17/12/2026) — `bg-white`, `text-gray-500`, `border-black`… cũng là
màu viết thẳng, chỉ đổi tên.
- `@theme` đặt `--color-*: initial`, nên app chỉ còn màu token.
- `customer-web/src/app/theme.test.ts` canh cả mã màu (hex, `rgb()`, `hsl()`) lẫn class màu mặc định trong mọi file
  `.ts`, `.tsx`, `.css`, trừ file token và file test.

Bản HTML còn khoảng 70 mã màu viết thẳng ngoài 15 biến của nó. Khi làm React **gom hết về bảng dưới**. Màu nào
không xếp được vào token nào thì đề xuất token mới, kèm tỷ lệ tương phản; không viết thẳng.

| Token | Dùng cho | Giá trị |
|---|---|---|
| `paper` | Nền trang | `#F7F4EE` |
| `surface` | Thẻ, panel, phiếu tìm xe, header, hộp thoại | `#FFFEFA` |
| `soft` | Nền nhẹ: chip đang chọn, nhãn mức tăng giá, khối cọc và phần còn lại trên đơn, băng giữ chỗ, khối "Ba khoản tiền", nền icon | `#E5EFED` |
| `ink` | Chữ chính | `#193437` |
| `muted` | Chữ phụ, nhãn ô | `#516263` |
| `line` | Đường chia, viền thẻ — chỉ để trang trí | `#D5DBD3` |
| `line-strong` | Viền của thứ bấm hoặc nhập được: ô nhập, nút phụ, chip, nút bộ lọc | `#818E89` |
| `accent` | Nút chính, vé giờ thuê, tổng tiền, liên kết, ghim đang chọn | `#075968` |
| `on-accent` | Chữ trên nền `accent` | `#FFFFFF` |
| `on-accent-muted` | Nhãn phụ trên vé giờ thuê ("Nhận xe", ngày) | `#D1E7E4` |
| `ok-bg` / `ok-ink` | Đã xác nhận, đã xác minh, miễn thế chấp | `#E2EFE4` / `#23513D` |
| `warn-bg` / `warn-ink` | Chờ trả cọc, chờ xác minh | `#F9EBCE` / `#67450B` |
| `neutral-bg` / `neutral-ink` | Đã huỷ, trạng thái lạ | `#E8EBE7` / `#4B5958` |
| `danger` / `danger-bg` | Chữ nút huỷ và lỗi / nền thông báo lỗi, nhãn bị từ chối | `#923B27` / `#F9E5DF` |
| `placeholder-bg` / `placeholder-ink` | Khối giữ chỗ khi xe chưa có ảnh (§9.6) | `#E9EEE9` / `#4C6561` |
| `focus` | Vòng focus bàn phím: nét 3px, cách 3px | `#075968` |
| `selection` | Nền chữ đang bôi đen | `#C4E2DF` |
| `backdrop` | Lớp phủ sau hộp thoại và menu điện thoại | `#142B2D` 50% |
| `shadow-small` · `shadow-ticket` | Hai bậc bóng | §9.8 |

**Tương phản chữ** — tối thiểu 4,5:1. Tính theo WCAG ngày 11/12/2026:

| Cặp | Tỷ lệ | Cặp | Tỷ lệ |
|---|---|---|---|
| `ink` / `paper` | 12,05 | `on-accent` / `accent` | 7,96 |
| `ink` / `surface` | 13,11 | `on-accent-muted` / `accent` | 6,16 |
| `muted` / `paper` | 5,84 | `accent` / `surface` | 7,89 |
| `muted` / `surface` | 6,35 | `accent` / `soft` | 6,79 |
| `muted` / `soft` | 5,46 | `danger` / `surface` | 7,23 |
| `ok-ink` / `ok-bg` | 7,64 | `danger` / `danger-bg` | 6,01 |
| `warn-ink` / `warn-bg` | 7,32 | `neutral-ink` / `neutral-bg` | 6,09 |
| `placeholder-ink` / `placeholder-bg` | 5,35 | | |

**Viền của thứ bấm hoặc nhập được** — tối thiểu 3:1 (WCAG 1.4.11):
- `line-strong` đạt 3,38 trên `surface` và 3,10 trên `paper`.
- `line` chỉ đạt 1,40:1, nên **không được làm viền duy nhất** của ô nhập, nút hay chip.
- Không đặt ô nhập hay chip trên nền `soft`: viền ở đó chỉ còn 2,90:1.

**Nền nút chính:**
- Không dùng sắc petrol sáng hơn `#0E7C8F`. Chữ trắng trên `#0E7C8F` đạt 4,89:1, vừa đủ; trên `#0E8FA6` chỉ 3,82:1, không đạt.
- Thêm token thì kiểm lại tỷ lệ.

### 9.2 Vì sao một giao diện sáng
- Tech Owner chọn khi duyệt bản HTML ngày 11/12/2026.
- Lý do chọn nền tối trước đây là để liền mạch với ảnh nền tối phủ mọi trang. Ảnh giờ chỉ còn ở trang đầu (§9.7),
  nên lý do đó không còn.
- Vẫn **chỉ một giao diện**: không nút chuyển, không lưu tuỳ chọn. `<html>` đặt `color-scheme: light`.
- Vẫn giữ token, để sau này thêm một bộ giá trị khác thì không phải sửa component.

### 9.3 Chữ
Hai họ chữ, cả hai đủ dấu tiếng Việt:

| Họ chữ | Dùng cho | Nạp |
|---|---|---|
| **Barlow Semi Condensed**, đậm 600 và 700 | Tiêu đề, giờ trên vé, số tiền lớn (tổng, giá ở kết quả), đồng hồ giữ chỗ, chữ AresOto | `@fontsource/barlow-semi-condensed`, chỉ hai độ đậm này |
| **Work Sans**, variable | Nội dung, nhãn, biểu mẫu, nút | `@fontsource-variable/work-sans` |

- Chỉ nạp subset `latin` + `vietnamese`. Tự host, không gọi Google Fonts lúc chạy.
- Gỡ `@fontsource-variable/inter`.
- Font dự phòng: `"Arial Narrow", sans-serif` cho tiêu đề; `system-ui, sans-serif` cho nội dung.

| Cấp | Họ chữ / cỡ / đậm | Dùng cho |
|---|---|---|
| Display | Barlow, 42–75px (`clamp(2.65rem, 5.3vw, 4.7rem)`), 600–700, cao dòng 1,0–1,07 | Tiêu đề phiếu tìm xe, tiêu đề màn |
| H2 | Barlow, 28–42px, 600 | Tiêu đề khối |
| H3 | Barlow, 22–29px, 600 | Tên xe trong thẻ, tiêu đề nhỏ |
| Giờ trên vé | Barlow, 32–56px, 600 | Giờ nhận và trả xe |
| Tổng tiền | Barlow, 34–50px, 600, màu `accent` | Dòng tổng trên báo giá và đơn |
| Body | Work Sans, 15–16px, 450, cao dòng 1,55 | Nội dung |
| Small | Work Sans, 12–14px, 550–650 | Nhãn ô, chip, ghi chú |

- Tiêu đề: `letter-spacing` từ −0,018 đến −0,035em, `text-wrap: balance`.
- **Không chữ nào dưới 12px.** Bản HTML còn vài chỗ 10,5–11,5px, làm React thì nâng lên:
  - chú thích bản đồ;
  - chữ "Chưa có ảnh";
  - ghi chú giá ở khổ hẹp.
- **Số tiền, giờ, đồng hồ, mã đơn** dùng `font-variant-numeric: tabular-nums` để cột số thẳng hàng và đồng hồ
  không nhảy chữ.

### 9.4 Hình khối và khoảng cách
- **Bo góc:**
  - nút, ô nhập: 8px;
  - nhãn trạng thái: 6px;
  - thẻ, panel: 11–16px;
  - chip: tròn hẳn.
- **Góc lệch** là dấu nhận diện, chỉ dùng ở hai chỗ: ảnh trang đầu `20px 5px 20px 5px`, khối "Ba khoản tiền"
  `5px 18px 5px 18px`.
- Phiếu tìm xe và bảng giá có **viền trên 4–5px màu `accent`**.
- **Chiều rộng:** nội dung tối đa 1280px, lề mỗi bên 16–64px, điện thoại 16px. Màn báo giá và đơn tối đa 1120px.
- **Vùng bấm tối thiểu 44×44px**, kể cả nút icon. Những chỗ bản HTML còn thấp hơn, làm React phải nâng lên:

  | Chỗ | Bản HTML |
  |---|---|
  | Tab gói thuê, chip, ô ngày trong lịch | 37px |
  | Liên kết ngày | 32px |
  | Ô giờ | 38px |
  | Nút phóng bản đồ | 35px |

  - **Tính là thứ bấm được:** nút, liên kết đứng riêng, chip, ô nhập, ô ngày, ghim bản đồ (bấm để mở thông tin).
  - **Ngoại lệ — liên kết nằm trong câu chữ** (thêm 12/12/2026): giữ theo cỡ dòng chữ, không nâng lên 44px.
    Ví dụ: "OpenStreetMap" trong dòng ghi nguồn bản đồ, một liên kết giữa câu thông báo. Theo WCAG 2.5.8, trường
    hợp liên kết inline. Nâng chúng lên 44px thì dòng chữ bị giãn, khó đọc.
  - Liên kết đứng riêng một dòng (ví dụ "Đăng ký tài khoản ngân hàng") **không** thuộc ngoại lệ.

### 9.5 Thành phần
| Thành phần | Quy ước |
|---|---|
| Nút chính | Nền `accent`, chữ `on-accent`, đậm 600, có `shadow-small`. **Mỗi màn chỉ một nút chính**: Tìm xe, Đặt xe, Tôi đã chuyển khoản… |
| Nút phụ | Nền `surface`, viền `line-strong`, chữ `ink`. Rê chuột: viền và chữ chuyển `accent` |
| Nút huỷ | Nút phụ, chữ `danger` |
| Chip lọc | Tròn hẳn, viền `line-strong`, có `aria-pressed`. Đang chọn: nền `soft`, viền và chữ `accent` |
| Nhãn trạng thái đơn | Chấm tròn cùng màu chữ đứng trước nhãn. `PENDING_PAYMENT` "Chờ trả cọc" = `warn` · `CONFIRMED` "Đã xác nhận" = `ok` · `CANCELLED` "Đã huỷ" = `neutral` · giá trị lạ "Chưa rõ trạng thái" = `neutral` (§3) |
| Phiếu tìm xe (trang đầu) | Thẻ `surface` chồng lên mép ảnh, viền trên `accent`, bóng `shadow-ticket`. Tab "Theo ngày / Theo giờ"; điểm tìm xe kèm hai nút "Dùng vị trí hiện tại" và "Chọn trên bản đồ" (§8). Hai ô giờ nhận và trả xe ngăn bằng nét đứt, hai bên có khấc tròn như cuống vé |
| Vé giờ thuê (báo giá, đơn, danh sách đơn) | Băng nền `accent`, hai ô "Nhận xe" và "Trả xe". Giờ chữ Barlow lớn, ngày nhỏ bên dưới màu `on-accent-muted`. Nét đứt trắng ngăn hai ô, khấc tròn ở giữa mép trên và mép dưới. Ghi rõ "giờ Việt Nam". Có khấc nên bóng dùng `filter: drop-shadow`, không dùng `box-shadow` |
| Bảng giá | Mỗi dòng một khoản (§5), số căn phải; dòng tiền thuê ghi ngày và loại ngày. **Mức tăng giá lấy từ `lines[].uplift`** của response, hiện nhãn `+20%` nền `soft` chữ `accent` — frontend không tự tính. Đường chia trước tổng phụ; nét đứt trước tổng. Tổng chữ Barlow lớn màu `accent`. Báo giá ghi "Số tiền cọc hiện sau khi tạo đơn."; trên đơn thêm khối `soft` gồm hai dòng "Cọc" và "Phần còn lại" |
| Đồng hồ giữ chỗ | Băng `soft` trên đầu màn đơn: icon đồng hồ, tiêu đề "Thời gian giữ chỗ còn lại", dòng "Hạn giữ chỗ lúc … (giờ Việt Nam)". Số đếm chữ Barlow màu `accent`, `role="timer"` |
| Thông tin chuyển khoản cọc | Mỗi dòng một trường; trường cần sao chép có nút icon 44px; kết quả sao chép báo bằng `role="status"` |
| Thẻ xe ở kết quả | Trái: ảnh 4:3 hoặc khối chưa có ảnh (§9.6). Giữa: tên xe; số chỗ · hộp số · nhiên liệu; nhãn "Miễn thế chấp" nền `ok-bg`; chi nhánh, địa chỉ, khoảng cách. Phải, ngăn bằng nét đứt: tổng tiền thuê, dòng "Tiền thuê cả kỳ · chưa gồm bảo hiểm" (BR-126), liên kết "Xem giá" |
| Ghim bản đồ | Nhãn bo 7px có đuôi nhọn, **chỉ ghi tên chi nhánh**. Đang chọn: nền `accent`, chữ `on-accent`; còn lại: nền `surface`, chữ `accent`, viền `line-strong` |
| Hộp thoại | Nền `surface`, bo 14px, `shadow-ticket`, phủ `backdrop`. Nút an toàn ("Giữ đơn") nhận focus đầu tiên |
| Thông báo nổi | Lỗi và kết quả thao tác (Tech Owner chốt 14/12/2026). Xếp chồng ở góc phải dưới header; điện thoại thì trải ngang. **Lỗi:** `role="alert"`, nằm đến khi khách đóng; câu lấy từ bảng lỗi `web-shared`, kèm mã truy vết. **Thành công:** `role="status"`, tự ẩn sau 6 giây, dừng đếm khi rê chuột hoặc focus. Nút đóng 44px; đóng xong focus về chỗ cũ. Nút hành động ("Thử lại", "Đăng nhập lại", "Đăng ký tài khoản ngân hàng") nằm trong thông báo, đóng thông báo thì nút ở lại tại chỗ. Lỗi nhập liệu cũng dùng thông báo nổi và đưa focus về ô cần sửa |
| Icon | Dạng nét: khung 24, nét 2px, đầu và góc tròn, kế thừa màu chữ. Icon trang trí thì `aria-hidden` |

### 9.6 Ảnh xe (BR-019)
- **Tỷ lệ:**
  - 4:3 ở danh sách, kết quả, đơn;
  - 16:9 cho ảnh lớn ở màn chi tiết xe;
  - `object-fit: cover`.
- Danh sách và kết quả dùng **bản thu nhỏ**; màn chi tiết dùng ảnh gốc.
- Ảnh đại diện là ảnh **đứng đầu** theo thứ tự backend trả — frontend không tự chọn.
- **Xe chưa có ảnh** (dữ liệu cũ, lỗi tải): khối `placeholder-bg` cùng tỷ lệ, hình xe vẽ nét màu `placeholder-ink`,
  chữ "Chưa có ảnh". Không làm vỡ bố cục.
- `alt` = hãng + dòng xe, ví dụ "Toyota Vios".

### 9.7 Ảnh trang đầu — chốt 11/12/2026
- **Chỉ trang đầu có ảnh**: một chiếc ô tô trên phố Việt Nam. Mọi màn khác dùng nền `paper`, không ảnh.
- **Bố cục:**
  - Máy tính: ảnh nằm bên phải, phiếu tìm xe chồng lên mép trái ảnh.
  - Điện thoại: ảnh lên trên, phiếu chồng lên mép dưới ảnh.
  - Bo theo góc lệch (§9.4).
- **Không chữ nào nằm trên ảnh** — phiếu tìm xe là thẻ nền đặc.
- **Ảnh là nội dung, không phải trang trí:**
  - Dùng `<img>`, `alt` là "Ô tô trên một con phố Việt Nam".
  - Có `fetchpriority="high"`.
  - `srcset` hai bản WebP: 1500px cho máy tính, 800px cho điện thoại.
  - **Mỗi bản ≤ 250 KB.** Bản HTML: 223 KB và 84 KB.
- **File:**
  - Bản gốc: `car-rental-docs/brand/pho-viet-goc.png`.
  - Bản dùng trong app: `customer-web/src/assets/pho-viet.webp` và `pho-viet-nho.webp`.
  - Ghi chú nguồn đặt cạnh: `customer-web/src/assets/pho-viet.source.md`.
  - Đổi ảnh thì chỉ thay file và ghi chú nguồn.

**Nguồn ảnh — Tech Owner duyệt 12/12/2026:**
- **Ảnh do AI tạo:** OpenAI ImageGen, tạo qua Codex ngày 11/12/2026.
- **Bản gốc:** PNG 1536×1024, SHA-256 `66c613c8358bc13d95943af3cbe243b958da940f5673081cf35a088d9c6bedb7`.
- **Nội dung:** không có logo hãng xe, biển số hay người.
- **Quyền dùng:**
  - Điều khoản sử dụng của OpenAI, mục Content, chuyển quyền đối với đầu ra cho người dùng, trong phạm vi pháp luật cho phép.
  - Quyền thuộc tài khoản Codex của Tech Owner, không phải của công ty.
  - Ảnh do AI tạo thường **không được bảo hộ bản quyền**. AresOto dùng được, nhưng không cấm được người khác dùng lại.
- **Ghi chú nguồn** gồm:
  - công cụ và ngày tạo;
  - câu lệnh đã dùng để tạo ảnh;
  - SHA-256 của bản gốc;
  - dòng "Ảnh do AI tạo".
  - Không ghi đường dẫn trên máy cá nhân, vì người khác không kiểm được.

**Ảnh mới sau này** cũng phải có nguồn trước khi vào repo: tác giả hoặc công cụ tạo ảnh, nơi lấy và giấy phép
dùng thương mại. Thiếu nguồn thì không commit.

### 9.8 Chiều sâu và chuyển động
Chiều sâu chỉ đến từ **hai bậc bóng màu petrol đậm**, không dùng đen thuần. Hướng này không có kính mờ, quầng sáng,
hay đường sáng mép trên.

| Bậc | Dùng cho | Giá trị |
|---|---|---|
| `shadow-small` | Thẻ, panel, thẻ xe, bản đồ, nút chính | `0 1px 2px rgb(23 52 52 / 9%), 0 4px 12px -6px rgb(23 52 52 / 12%)` |
| `shadow-ticket` | Phiếu tìm xe, bảng giá, hộp thoại, menu điện thoại, khung bộ lọc | `1px 3px 3px rgb(23 52 52 / 15%), 5px 15px 30px -4px rgb(23 52 52 / 19%)` |

Header nền `surface`, có đường viền dưới `line`.

| Chuyển động | Quy ước |
|---|---|
| Nút chính | Rê chuột: **giữ màu**, nâng 1px, bóng đậm hơn một chút. Bấm: hạ 1px. 150ms |
| Phóng to, thu nhỏ bản đồ | `transform: scale`, 220ms |
| Đang tải | Khối xương (skeleton) cùng hình dạng nội dung |
| Xuất hiện khi tải trang | **Không có** |

- **Tôn trọng `prefers-reduced-motion`:** tắt mọi chuyển động và hiệu ứng nâng, chỉ giữ bóng tĩnh.
- Chỉ animate `transform` và `opacity`.
- Không hiệu ứng nào chặn thao tác hay ẩn nội dung.

### 9.9 Cách viết
- **Tiền:** `1.990.000đ` — dấu chấm ngăn nghìn, `đ` viết liền số.
- **Ngày giờ:** `T6 18/12 · 08:00`, theo giờ Việt Nam.
- Gọi khách là "bạn". Câu ngắn, nói việc khách cần làm tiếp.
- Dùng đúng ba từ **cọc · phần còn lại · thế chấp** (glossary), không dùng từ đồng nghĩa.
- **Câu chữ nghiệp vụ lấy từ code và BR** — bảng lỗi ở `web-shared`, câu hướng dẫn BR-130 — không đặt câu mới.

### 9.10 Tên thương hiệu và logo — chốt 11/12/2026
**Tên thương hiệu: AresOto** (Tech Owner chốt 10/12/2026). Viết đúng hoa thường `AresOto`, liền, không dấu cách.

**Logo: khiên petrol phẳng, trong khiên là hình xe màu trắng ngà khoét rỗng.** Logo chỉ có hai màu, không gradient,
không khối 3D. Khiên nói "an toàn, được bảo vệ", chiếc xe nói "thuê xe".

| Bản | Kích thước | Dùng cho |
|---|---|---|
| Logo đầy đủ | Khung 42×48 | Header, cạnh chữ "AresOto"; trang nhận diện |
| Bản giản lược | Khung 24×24, xe ít chi tiết | Favicon, chỗ dưới 24px |

**File:**
- File gốc: `car-rental-docs/brand/aresoto-logo.svg` và `aresoto-favicon.svg`.
- Trong code: `customer-web/src/assets/logo.svg` và `favicon.svg`.
- SVG là chỗ **duy nhất được viết mã màu** (§9.1).
- Logo không có gradient, nên nhúng nhiều lần cũng không lo trùng `id`.

**Cách đặt:**
- Header: logo có `alt=""`, đứng cạnh chữ "AresOto" (Barlow 700, `letter-spacing` −0,045em, màu `ink`).
- Cả cụm là một liên kết, `aria-label="AresOto · Trang tìm xe"`.
- `<title>` các trang có dạng "… | AresOto"; `theme-color` là `#075968`.

⚠️ Logo là bản phác. Trước production nên để người thiết kế chuyên nghiệp vẽ lại, và **kiểm tra trùng nhãn hiệu**
cho cả tên AresOto lẫn hình logo.
