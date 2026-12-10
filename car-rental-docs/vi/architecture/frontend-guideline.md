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

**Bản đồ tối** (§9 — giao diện chỉ có tối): lớp tile đổi màu bằng bộ lọc CSS (`invert` + `hue-rotate`) **chỉ
trên lớp tile**, ghim và nhãn giữ nguyên màu. Đủ cho local; trước production chọn nhà cung cấp có sẵn kiểu bản đồ tối.

⚠️ **Trước production phải quyết:**
- **Nhà cung cấp tile.** Chính sách của OSM cấm dùng server tile công cộng cho ứng dụng có lưu lượng thật.
  Ứng viên: MapTiler, Stadia (gói có key), Goong, VietMap (địa chỉ Việt Nam tốt hơn, có phí).
- **Ô tìm theo địa chỉ** — cần thêm một nhà cung cấp geocoding, có phí hoặc giới hạn lượt gọi. Lát cắt 1
  chưa có.

## 9. Hệ thống thiết kế `customer-web`
**Chốt 09–10/12/2026 (Tech Owner).** Mockup tham chiếu: `car-rental-docs/design/customer-web-mockup/` — HTML
tĩnh, mở bằng double-click (trang đầu, kết quả + bản đồ, chi tiết xe + báo giá, đơn chờ chuyển cọc, logo). Chỉ áp dụng cho `customer-web`; `admin-web` giữ
Ant Design (§1a).

**Phong cách:** tươi, năng động trên nền tối — ảnh xe thật làm nền, một màu nhấn xanh dương, góc bo lớn, nhiều khoảng thở.
Không gradient, không emoji làm icon, không thẻ viền trái.

### 9.1 Màu — một giao diện tối, token theo vai trò
**Chỉ có giao diện tối** (Tech Owner chốt 10/12/2026 — bỏ nút chuyển sáng/tối). Code **chỉ dùng tên token**,
không viết mã màu trong component. Mỗi token là một biến CSS; Tailwind đọc biến qua `@theme inline`. Giữ
token thay vì mã màu để sau này thêm giao diện sáng chỉ cần thêm một bộ giá trị.

| Token | Dùng cho | Giá trị |
|---|---|---|
| `bg` | Nền khung nội dung | `#0B1020` |
| `surface` | Thẻ, panel, ô tìm xe | `#151B2E` |
| `chip` | Nền ô nhập, chip, nhóm nút | `#1E2640` |
| `ink` | Chữ chính | `#F3F5FB` |
| `muted` | Chữ phụ, nhãn | `#A7AECB` |
| `line` | Viền, đường chia | `#2A3352` |
| `inverse` / `on-inverse` | Mục menu đang chọn, chip lọc đang chọn, đồng hồ đếm ngược | `#F3F5FB` / `#10162F` |
| `accent` | Nút chính, ghim chi nhánh đang chọn, băng giữ chỗ | `#2563EB` (Tech Owner đổi từ cam sang xanh dương 10/12/2026) |
| `on-accent` | Chữ trên nền `accent` | `#FFFFFF` |
| `accent-soft` | Nhãn nhẹ, mức tăng giá (+20%) | `#2563EB` 22% |
| `danger` | Chữ nút huỷ, lỗi | `#FF8A80` |
| `ok-bg` / `ok-ink` | Trạng thái tốt (đã xác nhận, đã duyệt) | `#123D2B` / `#7EE2B0` |
| `warn-bg` / `warn-ink` | Trạng thái chờ (chờ chuyển cọc) | `#3D2E0F` / `#FFD08A` |
| `focus` | Vòng focus bàn phím | `#F3F5FB` |
| `glass` | Nền header kính mờ (§9.8) | `#151B2E` 72% |
| `scrim` | Lớp phủ tối trên ảnh nền (§9.7) | `#050812` 62% |
| `shadow-sm` · `shadow-md` · `shadow-lg` · `glow` | Bóng đổ ba bậc và quầng xanh cho nút chính | §9.8 |

Chữ trắng trên `accent` đạt 5,2:1. **Không dùng sắc xanh sáng hơn cho nền nút** — `#3B82F6` với chữ trắng chỉ 3,7:1, không đạt.
Chữ đạt tối thiểu 4,5:1 trên nền của nó; thêm token mới thì kiểm lại tỷ lệ.

### 9.2 Vì sao chỉ tối
Ảnh nền (§9.7) là ảnh thật, tông tối; khung và thẻ tối liền mạch với ảnh. Một giao diện thì ít trạng thái
phải giữ đúng màu hơn — mockup hai giao diện đã lộ lỗi khung trong suốt ở bản tối. Không có nút chuyển,
không lưu tuỳ chọn, `<html>` đặt sẵn `color-scheme: dark` để thanh cuộn và ô nhập của trình duyệt cũng tối.

### 9.3 Chữ
Phông **Nunito** (biến thể variable, đủ dấu tiếng Việt) cho toàn bộ giao diện — nét bo tròn, thân thiện.
Tự host qua gói `@fontsource-variable/nunito`, chỉ nạp subset `latin` + `vietnamese`; không gọi Google Fonts
lúc chạy. Thay `@fontsource-variable/inter` hiện tại.

| Cấp | Cỡ / đậm | Dùng cho |
|---|---|---|
| Display | 56 / 800 (điện thoại 36) | Tiêu đề trang đầu |
| H1 | 40 / 800 (điện thoại 28) | Tên xe, tiêu đề màn |
| H2 | 20–32 / 800 | Tiêu đề khối |
| Body | 15–16 / 400–600, cao dòng 1,6 | Nội dung |
| Small | 13–14 / 600–700 | Nhãn, chip, ghi chú |

Không chữ nào dưới 12px. **Số tiền và đồng hồ** dùng `font-variant-numeric: tabular-nums` để cột số
thẳng hàng và đồng hồ không nhảy chữ.

### 9.4 Hình khối và khoảng cách
- Bước khoảng cách 4px. Đệm thẻ 20–28px; khoảng giữa các khối 20–28px.
- Bo góc: chip, nhãn, tab = tròn hẳn (`999px`) · ô nhập, nút = 14–18px · thẻ = 24px · panel lớn = 28–32px.
- Chiều rộng nội dung tối đa 1200–1320px, đệm hai bên 24px (điện thoại 16px).
- **Vùng bấm tối thiểu 44×44px**, kể cả nút icon.

### 9.5 Thành phần
| Thành phần | Quy ước |
|---|---|
| Nút chính | Nền `accent`, chữ `on-accent`, đậm 800. **Mỗi màn chỉ một nút chính** (Tìm xe, Xem báo giá, Đặt xe, Tôi đã chuyển cọc) |
| Nút phụ | Nền `surface`, viền `line` |
| Nút huỷ | Nút phụ, chữ `danger` |
| Chip lọc | Viền `line`, tròn hẳn; đang chọn = nền `inverse` kèm nút bỏ chọn |
| Nhãn trạng thái đơn | `PENDING_PAYMENT` "Chờ chuyển cọc" = `warn` · `CONFIRMED` "Đã xác nhận" = `ok` · `CANCELLED` "Đã huỷ" = `chip` + `muted` · giá trị lạ = trung tính (§3) |
| Bảng giá | Mỗi dòng một khoản (§5), số căn phải; đường chia trước tổng phụ và trước tổng; tổng to nhất |
| Đồng hồ giữ chỗ | Băng nền `accent` trên đầu màn đơn, số đếm trong ô `inverse`, `role="timer"` |
| Ghim bản đồ | Nhãn tròn hẳn "Tên chi nhánh · N xe"; chi nhánh đang chọn nền `accent`, còn lại `inverse` |
| Icon | Dạng nét, dày 2px, kế thừa màu chữ; trang trí thì `aria-hidden` |

### 9.6 Ảnh xe (BR-019)
- Tỷ lệ **4:3** ở danh sách, kết quả, đơn; **16:9** cho ảnh lớn ở màn chi tiết xe. `object-fit: cover`.
- Danh sách và kết quả dùng **bản thu nhỏ**; màn chi tiết dùng ảnh gốc.
- Ảnh đại diện là ảnh **đứng đầu** theo thứ tự backend trả — frontend không tự chọn.
- Xe chưa có ảnh (dữ liệu cũ, lỗi tải): khối nền `chip` cùng tỷ lệ, không vỡ bố cục.
- `alt` = hãng + dòng xe, ví dụ "Toyota Vios".

### 9.7 Ảnh nền website — chốt 10/12/2026
- **Mọi màn** có ảnh xe hơi thật làm nền, **cố định khi cuộn** (`background-attachment: fixed`), phủ `scrim`.
- Nội dung báo giá, đơn, giấy tờ, kết quả tìm kiếm nằm trong **một khung trơn** (`bg`, bo 32px, `shadow-lg`)
  đặt trên ảnh, cách mép 16px — số và chữ không bao giờ nằm trực tiếp trên ảnh.
- **Không chữ nào nằm trực tiếp trên ảnh**, kể cả phần đầu trang chủ: tiêu đề đặt trong một **khung kính tối**
  (nền `#0B1020` 62%, `backdrop-filter: blur(16px)`), chữ trắng. Lý do: ảnh có vùng trời sáng, chữ trắng
  đè thẳng lên thì không đọc được (Tech Owner phát hiện khi xem mockup 10/12/2026).
- Canh ảnh `center 78%` để phần đường và xe hiện ra, bớt vùng trời.
- Ảnh hiện tại: xe hatchback đỏ trên đường, chụp từ trên cao — Unsplash, tác giả Maksim Tarasov
  (`unsplash.com/photos/bFTVxTo266E`), giấy phép Unsplash: dùng thương mại miễn phí, không bắt buộc ghi tên.
  File gốc: `car-rental-docs/brand/background-car.jpg`. Bản dùng trong app đặt ở `customer-web/src/assets/`
  cùng ghi chú nguồn; đổi ảnh chỉ thay file.
- Xuất **WebP/AVIF**, rộng 1920px cho máy tính và bản cắt dọc khoảng 900px cho điện thoại, mỗi bản ≤ 250 KB.
  Ảnh là trang trí: đặt bằng CSS, không phải `<img>`, nên trình đọc màn hình bỏ qua.
- Trên điện thoại `background-attachment: fixed` bị nhiều trình duyệt bỏ qua hoặc giật — dùng một lớp
  `position: fixed` riêng chứa ảnh thay vì `attachment: fixed`.

### 9.8 Chiều sâu và chuyển động — chốt 10/12/2026
Hướng: bóng đổ mềm nhiều lớp, kính mờ, chuyển động ngắn và êm — **lấy cảm hứng** cách các trang sản phẩm
lớn tạo chiều sâu, không sao chép thiết kế của hãng nào.

| Bậc | Dùng cho | Giá trị |
|---|---|---|
| `shadow-sm` | Dòng danh sách, thẻ nhỏ trong khung | `0 1px 2px` đen 40% |
| `shadow-md` | Thẻ xe, thẻ bước, khối trong màn đơn, bản đồ | `0 8px 20px` đen 45% |
| `shadow-lg` | Khung nội dung trên ảnh nền, ô tìm xe, panel báo giá, thẻ đang nổi khi rê chuột | `0 24px 60px` đen 60% |
| `glow` | Nút chính, băng giữ chỗ | `0 10px 28px` xanh `accent` 55% |

Cả bốn bậc kèm `inset 0 1px 0` trắng 5–7% — đường sáng mảnh ở mép trên, làm thẻ trông có khối trên nền tối.

| Hiệu ứng | Quy ước |
|---|---|
| Header kính mờ | Nền `glass` + `backdrop-filter: blur(20px) saturate(180%)` |
| Thẻ nổi khi rê chuột | Nâng 4px, chuyển `shadow-md` → `shadow-lg`, 350ms, `cubic-bezier(.2,.8,.2,1)` |
| Nút chính | Rê: sáng hơn 6%, nâng 1px · bấm: thu nhỏ còn 97% |
| Xuất hiện khi tải trang | Mờ dần và trượt lên 24px, 800ms; các phần tử liền nhau trễ 80ms |

- **Tôn trọng `prefers-reduced-motion`:** tắt hết chuyển động và nâng thẻ, chỉ giữ bóng tĩnh.
- Chỉ animate `transform` và `opacity` — không animate kích thước hay bóng liên tục, tránh giật trên điện thoại yếu.
- Không hiệu ứng nào chặn thao tác: nội dung bấm được ngay, kể cả khi đang chạy hiệu ứng xuất hiện.

### 9.9 Cách viết
- Tiền: `1.990.000đ` — dấu chấm ngăn nghìn, `đ` liền số. Ngày giờ: `T6 18/12 · 08:00`, giờ Việt Nam.
- Gọi khách là "bạn". Câu ngắn, nói việc khách cần làm tiếp.
- Dùng đúng ba từ **cọc · phần còn lại · thế chấp** (glossary), không dùng từ đồng nghĩa.

### 9.10 Tên thương hiệu và logo — chốt 10/12/2026
**Tên thương hiệu: AresOto** (Tech Owner chốt 10/12/2026). Viết đúng hoa thường `AresOto`, liền, không dấu cách.

**Logo: khiên bao bọc một chiếc xe**, kiểu mạnh mẽ, khối 3D — khiên nói "an toàn, được bảo vệ", chiếc xe nói "thuê xe".
- **File gốc:** `car-rental-docs/brand/aresoto-logo.svg` (vector) và `aresoto-logo-1024.png` (ảnh 1024px để xem
  nhanh, gửi người khác). Sửa logo thì sửa file SVG rồi xuất lại PNG.
- Khối 3D dựng bằng: 10 lớp đùn phía sau tạo độ dày; viền khiên ánh kim từ trắng xanh sang xanh đậm; một đường
  vát sáng–tối; mặt khiên đổ sâu với bóng trong ở mép trên và vệt bóng loáng; xe trắng bạc có phản chiếu trên kính,
  đèn pha phát sáng, vệt tốc độ phía sau; bóng đổ dưới chân khiên.
- Trong code: chép SVG vào `customer-web/src/assets/logo.svg`, dùng chung header, favicon, icon. Logo có
  `aria-label="AresOto"` khi đứng một mình; cạnh chữ AresOto thì `aria-hidden`. Mỗi lần nhúng inline phải đổi
  `id` của gradient cho khỏi trùng.
- **Dưới 24px** (favicon) chi tiết không còn đọc được — cần một bản giản lược: khiên một màu, xe trắng, không đùn.

⚠️ Logo là bản phác của Chief Architect. Trước production nên để người thiết kế chuyên nghiệp vẽ lại, và **kiểm
tra trùng nhãn hiệu** cho cả tên AresOto lẫn hình logo.
