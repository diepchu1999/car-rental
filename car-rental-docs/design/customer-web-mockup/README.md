# Bản mẫu `customer-web` — AresOto

Codex dựng bản HTML tĩnh này ở Task 12b, Phần 1. Tech Owner duyệt ngày 11/12/2026. Phần bắt buộc nằm ở
**frontend-guideline §9**: token màu, chữ, vùng bấm, ảnh, logo, quy tắc tương phản. Bản mẫu chỉ là tham chiếu
cho bố cục và cách trình bày, không phải bản vẽ phải khớp từng pixel. Chỗ bản mẫu khác §9 thì làm theo §9.

## Cách mở
Double-click file `index.html`. Không cần build, không cần server, không gọi API.

| File | Nội dung |
|---|---|
| `index.html` | Mục lục 40 trạng thái, chia bốn nhóm: tìm và đặt xe, quản lý chuyến đi, hồ sơ khách thuê, phiên đăng nhập |
| `home.html` | Bắt đầu một chuyến mẫu: tìm xe → chọn xe → đăng nhập mẫu → báo giá → đặt xe → báo chuyển cọc → huỷ |
| `mobile.html` | Khung xem rộng 375px, đổi được màn và trạng thái |
| `brand.html` | Logo, favicon, hai màu chính, hai họ chữ |

Trạng thái chọn qua tham số `?state=` trên địa chỉ, hoặc qua ô "Trạng thái mẫu" ở chân trang.

## Đọc bản mẫu cho đúng
- **Số liệu là ví dụ:** tên xe, chi nhánh, giá, mã đơn, tài khoản chuyển khoản `DEMO`. App thật hiện đúng dữ
  liệu API trả về.
- **Bản đồ là sơ đồ minh hoạ vẽ bằng SVG.** App thật dùng tile OpenStreetMap (frontend-guideline §8).
- **Không đưa vào app:**
  - thanh công cụ duyệt ở chân trang;
  - ô chọn "Mẫu lý do từ chối" và nút "Dùng hai ảnh mẫu" ở màn giấy tờ;
  - tham số `state` và `auth`.
- **Một số chỗ cần sửa khi làm React** (§9.3, §9.4):
  - vài chỗ chữ dưới 12px;
  - vài vùng bấm dưới 44px;
  - khoảng 70 mã màu viết thẳng phải gom về token (§9.1).
- **Bản này khác bản codex bàn giao ở một chỗ:** câu về cọc ở trang đầu có thêm "Chỉ hoàn khi huỷ đơn đúng quy
  định" (BR-202, review 11/12/2026).

## Ảnh trang đầu không kèm trong bản mẫu
Tech Owner duyệt nguồn ảnh ngày 12/12/2026. Ảnh do AI tạo; nguồn ghi ở frontend-guideline §9.7.

Bản mẫu vẫn **không** kèm `assets/pho-viet.webp` và `assets/pho-viet-nho.webp`, để repo không giữ hai bản sao
của cùng một ảnh. Mở bản này thì khung ảnh ở trang đầu trống, chỉ hiện chữ thay thế. Xem ảnh ở:
- `customer-web/src/assets/` — bản dùng trong app;
- `car-rental-docs/brand/pho-viet-goc.png` — bản gốc.

## Tài nguyên
- **Logo:** `assets/khien-xe.svg` và `assets/favicon.svg`. Đây là bản sao; file gốc ở
  `../../brand/aresoto-logo.svg` và `../../brand/aresoto-favicon.svg`.
- **Font:** Barlow Semi Condensed và Work Sans, nhúng trong `assets/fonts.css`, giấy phép SIL OFL ở
  `assets/license-*.txt`. App thật nạp font bằng gói Fontsource (§9.3), không dùng file này.
