# ADR-0016: Một repo, mỗi thành phần một image và một pipeline CI

- Trạng thái: ACCEPTED · 11/12/2026 · Tech Owner

## Bối cảnh
Repo `car-rental` đang chứa tất cả:
- backend `car-rental-api`;
- phần mở rộng Keycloak `car-rental-keycloak`;
- hai web `customer-web`, `admin-web` và gói dùng chung `web-shared`;
- tài liệu, `infra/`, `postman/`.

Chưa có Dockerfile, chưa có CI. Hạ tầng local chạy bằng `infra/docker-compose.yml`; jar của Keycloak được mount
vào image gốc. Sắp tới cần một môi trường thử nghiệm, nên phải build image và chạy CI.

Câu hỏi đặt ra: tách mỗi thành phần ra một repo để build và chạy CI riêng, hay giữ chung một repo.

## Quyết định

### 1. Giữ một repo
Cấu trúc thư mục giữ nguyên như development-guideline §5. "CI riêng, image riêng" làm **trong cùng repo**, không
cần tách repo.

### 2. Bốn thành phần triển khai, mỗi thành phần một image

| Thành phần | Image chứa gì |
|---|---|
| `car-rental-api` | Ứng dụng Spring Boot (Java 25) |
| `car-rental-keycloak` | Image Keycloak **đóng sẵn** SPI, đã chạy `kc.sh build`; không mount jar lúc chạy |
| `customer-web` | Bản build tĩnh của Vite |
| `admin-web` | Bản build tĩnh của Vite |

Những thư mục sau **không** phải thành phần triển khai: `web-shared` được gói vào bản build của hai web;
`car-rental-docs`, `postman` và `infra` là tài liệu và hạ tầng local.

Dockerfile đặt trong thư mục của chính thành phần đó (development-guideline §5, quy tắc 1). Chỉ tạo khi
làm task môi trường thử nghiệm (quy tắc 6).

### 3. Mỗi thành phần một workflow, lọc theo đường dẫn
Dùng GitHub Actions, mỗi thành phần một file trong `.github/workflows/`. Khi có PR, workflow **chỉ chạy nếu
đường dẫn liên quan thay đổi**:

| Workflow | Chạy khi đổi | Việc |
|---|---|---|
| backend | `car-rental-api/**` | Toàn bộ test, gồm `ArchitectureRulesTest` và `OpenApiContractIntegrationTest`; build image |
| keycloak | `car-rental-keycloak/**`, `infra/keycloak/**` | Toàn bộ test; build image |
| customer-web | `customer-web/**`, **`web-shared/**`**, **`car-rental-api/openapi/openapi.json`**, file cấu hình gốc của pnpm | `check:api`, typecheck, lint, test, build; build image |
| admin-web | Như `customer-web`, thay thư mục app thành `admin-web/**` | Như `customer-web` |

- **File cấu hình gốc của pnpm:** `package.json`, `pnpm-workspace.yaml`, `pnpm-lock.yaml`, `tsconfig.base.json`,
  `eslint.config.mjs`, `.nvmrc`.
- Sửa file workflow của thành phần nào thì chạy workflow của thành phần đó.

**Đẩy lên `main` thì chạy cả bốn workflow, không lọc.** Bộ lọc đường dẫn là chỗ dễ sai nhất của cách làm này: thêm
một thư mục dùng chung mà quên đưa vào bộ lọc thì PR vẫn xanh mà không ai kiểm. Chạy đủ trên `main` để bắt lỗi
đó, chậm nhất một lần merge.

### 4. Hợp đồng API giữ bằng hai test ở hai đầu, trong cùng một commit
- **Phía backend:** `OpenApiContractIntegrationTest` so đặc tả sinh từ code với `car-rental-api/openapi/openapi.json`
  đã commit.
- **Phía frontend:** `check:api` so client TypeScript trong `web-shared` với chính file đó.

Đổi API mà quên một đầu thì một trong hai workflow đỏ, ngay trong PR đó.

### 5. Image gắn tag theo mã commit; triển khai từng thành phần độc lập
Mỗi image mang mã commit đã build ra nó. Triển khai lại một thành phần không kéo theo ba thành phần kia. Muốn
biết một môi trường đang chạy code nào thì chỉ cần đọc tag.

### 6. CI chỉ kiểm và build, không ghi vào git
Workflow không commit, không push, không sửa nhánh, không tự merge. Ví dụ: không có bước tự định dạng code
rồi commit lại. Đây là CLAUDE.md, quy tắc số hai, áp cho máy: chỉ Tech Owner ghi vào git.

### 7. Bí mật chỉ nằm ở nơi lưu bí mật
Bí mật của CI nằm trong GitHub Actions secrets; bí mật của môi trường nằm ở môi trường đó. **Không** nằm trong
repo, không nằm trong image, không in ra log của workflow.

### 8. Ngoài local, Keycloak không có SMS giả
Image Keycloak dùng cho bất kỳ môi trường nào ngoài local thì:
- **không chứa** `car-rental-keycloak-*-local-sms.jar` — adapter này ghi OTP ra log (`car-rental-keycloak/README.md`);
- **không chạy** `start-dev`.

Jar SMS giả chỉ được mount trong `infra/docker-compose.yml` cho local.

**Môi trường thử nghiệm — Tech Owner chốt 12/12/2026.** Người dùng là Tech Owner và vài người được mời, chỉ dùng dữ
liệu giả. Image Keycloak của môi trường này kèm một **JAR SMS thử nghiệm riêng**, không phải JAR local:
- chỉ nhận các số điện thoại có trong **danh sách số thử** khai báo trong cấu hình; số ngoài danh sách bị từ chối;
- **không gửi SMS nào**; mã OTP của số thử là **một mã cố định** đọc từ bí mật của môi trường. Mã này không nằm
  trong repo, không nằm trong image, không in ra log;
- thiếu danh sách số thử hoặc thiếu mã thì **từ chối khởi động**;
- giới hạn gửi và nhập mã của BR-129 vẫn áp như cũ, vì phần lõi OTP không đổi.

Image cho môi trường chạy thật **không bao giờ** kèm JAR này. JAR lõi không có đường nào bật mã cố định chỉ bằng
cấu hình.

Lý do: chạy thật chưa có nhà cung cấp SMS. Người được mời không đọc được log máy chủ, nên mã ngẫu nhiên ghi vào log
chỉ dùng được khi một mình Tech Owner thử. Người lạ không có số trong danh sách nên không đăng nhập được, kể cả
khi biết mã.

## Lý do
Code hiện tại có bốn chỗ ràng các thành phần với nhau. Tách repo sẽ cắt đứt cả bốn.

1. **Frontend đọc thẳng đặc tả của backend.**
   - `web-shared` sinh client từ `../car-rental-api/openapi/openapi.json` (lệnh `generate:api`).
   - Tách repo thì đặc tả phải được đóng gói, đánh số phiên bản và đẩy lên registry; sau đó frontend nâng phiên bản.
   - Lệch API khi đó lộ ra ở lần nâng phiên bản, không còn lộ ngay trong PR đổi API (quyết định 4).
2. **Hai web dùng chung `web-shared` qua pnpm workspace** (frontend-guideline §1a).
   - Tách hai web ra hai repo thì `web-shared` phải thành package npm có phiên bản riêng.
   - Khi đó mỗi lần sửa bảng thông báo lỗi tiếng Việt phải publish lại package rồi nâng phiên bản ở cả hai app.
3. **Mỗi task là một lát cắt dọc chạm nhiều thành phần** (ADR-0012).
   - Task 11 sửa cùng lúc authenticator `car-rental-web-client-session`, realm và phần khôi phục phiên ở frontend.
   - Tên vai như `DOCUMENT_VERIFIER` nằm ở backend, `infra/keycloak/realm-export.json` và `web-shared`.
   - Một repo: một lát cắt là một PR, merge một lần.
   - Nhiều repo: phải merge theo đúng thứ tự; giữa hai lần merge, hệ thống ở trạng thái lệch.
4. **Quy trình review đọc một diff.** Review vòng 2 đọc diff từ commit trước task (`.ai/prompts/review.md`). Tách repo
   thì phải gom diff từ nhiều repo, mà vẫn chỉ có một người chạy git.

## Phương án đã cân nhắc

| Phương án | Được | Mất |
|---|---|---|
| **Bốn repo**: backend, keycloak, customer-web, admin-web | Phân quyền đọc theo repo; mỗi repo có lịch sử gọn; CI tách tự nhiên | Mất cả bốn chỗ ràng ở mục Lý do. Phải publish `web-shared` và đặc tả API. Mỗi lát cắt thành 3–4 PR phải merge theo thứ tự. Một người chạy git cho bốn repo |
| **Hai repo**: backend + keycloak, và frontend | Vẫn giữ được `web-shared` trong workspace | Vẫn đứt đường dẫn tới đặc tả API, vẫn tách đôi mỗi lát cắt |
| **Một repo, CI lọc theo đường dẫn** (chọn) | Giữ nguyên bốn chỗ ràng; mỗi thành phần vẫn có image và pipeline riêng | Phải giữ bộ lọc đường dẫn cho đúng (quyết định 3 có lưới chặn). Ai có quyền vào repo thì thấy toàn bộ code |

## Hệ quả
- **Task môi trường thử nghiệm** phải làm:
  - bốn Dockerfile và bốn workflow;
  - image Keycloak đóng sẵn SPI, không có SMS giả.
- **Thêm thư mục dùng chung mới** thì phải thêm nó vào bộ lọc của mọi workflow phụ thuộc. Quên thì lần chạy đủ
  trên `main` sẽ bắt được.
- **`infra/keycloak/realm-export.json` đang khai báo địa chỉ `localhost`.** Môi trường khác cần redirect URI và
  web origin riêng. Không dùng ký tự đại diện (frontend-guideline §6).
- **Quyền đọc không chia nhỏ được:** ai được mời vào repo đều thấy hết code. Chấp nhận ở giai đoạn 1, khi chỉ có
  Tech Owner và AI.
- **Ứng dụng mobile (ADR-0009)** vào cùng repo, ở thư mục `mobile/` như development-guideline §5. Nó có workflow
  riêng theo đúng cách trên, để dùng lại kiểu API sinh từ cùng đặc tả.

## Khi nào xem lại
Tách repo chỉ khi có ít nhất một trong các điều sau:
- **Có người ngoài chỉ được xem một phần code.** GitHub không giới hạn quyền đọc theo thư mục, nên đây là lý do
  thật để tách.
- **Có đội riêng với lịch phát hành riêng,** và API đã ổn định, có đánh phiên bản (api-guideline, `v1` cho mobile).
- **CI chậm vì repo lớn, và có số đo chứng minh.** Chưa đo thì chưa phải vấn đề.

## Chưa chốt — quyết trong task môi trường thử nghiệm
- **Registry chứa image.** Ứng viên: GitHub Container Registry, cùng nơi với repo. Repo đang **công khai**, nên
  image đẩy lên đó cũng công khai. Điều này chỉ chấp nhận được vì image không chứa bí mật (quyết định 7).
- **Nơi chạy và cách triển khai.**
- **Cách phục vụ hai web tĩnh.** Cần reverse proxy đưa `/api` về cùng origin, vì backend không mở CORS
  (frontend-guideline §1a).
