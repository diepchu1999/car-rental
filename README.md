# car-rental

Nền tảng cho thuê xe hơi — marketplace P2P **cộng** đội xe của chính công ty.

## Trạng thái

Số liệu dự án — số quy tắc đã chốt, module đã xong, số test — ghi **duy nhất** ở mục "Trạng thái" của
[`CLAUDE.md`](CLAUDE.md). README không chép lại: hai nơi cùng ghi một con số thì sớm muộn sẽ lệch.

## Cấu trúc dự kiến

```text
car-rental/
├── CLAUDE.md              contract cho Claude (Chief Architect)
├── AGENTS.md              contract cho codex (Principal Engineer)
├── car-rental-docs/       tài liệu — nguồn sự thật duy nhất
├── car-rental-api/        backend Spring Boot
├── car-rental-keycloak/   provider OTP, Java 21, nạp vào Keycloak local
├── customer-web/          web khách thuê             (chưa tạo)
├── admin-web/             web vận hành               (chưa tạo)
├── mobile/                React Native               (chưa tạo)
└── infra/                 docker-compose cho local
```

## Bắt đầu từ đâu

1. [`CLAUDE.md`](CLAUDE.md) — quy tắc làm việc
2. [`car-rental-docs/README.md`](car-rental-docs/README.md) — chỉ mục và thứ tự đọc

## Ba điều quan trọng nhất cần biết

**Đây là hệ thống phân bổ tài nguyên vật lý không nhân bản được.** Trùng lịch được chặn bằng ràng
buộc của PostgreSQL, không bằng logic ứng dụng (ADR-0005).

**Đơn thuê đóng băng mọi giá trị tại thời điểm tạo.** Admin đổi cấu hình không được ảnh hưởng đơn
đã có (ADR-0014).

**Biên bản bàn giao là bằng chứng pháp lý, không phải giấy tờ hành chính.** Nó quyết định công ty
hay khách trả tiền phạt nguội (ADR-0015).

## Chạy local

### Yêu cầu

- Docker Desktop đang chạy.
- JDK 25 hoặc mới hơn.
- Không cần cài Maven vì repo đã có Maven Wrapper.

Các lệnh dưới đây được chạy từ thư mục gốc của repo.

### 1. Chuẩn bị cấu hình local

Nếu chưa có `.env`, tạo từ file mẫu:

```bash
test -f .env || cp .env.example .env
```

Mở `.env`, thay các giá trị mẫu bằng giá trị local của bạn. Không commit file `.env`.

**Bảo hiểm bắt buộc khai báo (BR-231):** đặt `CAR_RENTAL_INSURANCE_CALCULATION` và
`CAR_RENTAL_INSURANCE_VALUE` trước khi khởi động backend, kể cả khi chạy từ IntelliJ.
`.env.example` để trống hai giá trị vì chưa có mức phí thật được chốt.

- `PER_BILLING_DAY`: giá trị là số nguyên VND > 0, nhân số ngày tính tiền; gói giờ luôn một ngày.
- `PERCENT_OF_RENT`: giá trị là tỷ lệ thập phân > 0; `0.1` nghĩa là 10%, không đặt trần 100%.

Để thử local bằng dữ liệu giả, bạn có thể tự đặt trong `.env`:

```dotenv
CAR_RENTAL_INSURANCE_CALCULATION=PER_BILLING_DAY
CAR_RENTAL_INSURANCE_VALUE=100000
```

100.000 VND ở đây chỉ là dữ liệu thử, không phải giá bảo hiểm thật hay mặc định của ứng dụng.
Thiếu/rỗng, giá 0/âm hoặc phí cố định có phần lẻ làm startup thất bại, log nêu tên
`car-rental.pricing.insurance.calculation` hoặc `car-rental.pricing.insurance.value`.
Mức tăng cuối tuần/lễ dùng dạng thập phân, không âm; hạn báo giá phải dương.
Nguồn tham số hiện là cấu hình ứng dụng, đổi cần khởi động lại; lịch lễ nằm trong YAML,
không tự suy ngày nghỉ liền kề. Trước khi chạy với khách thật phải có module config (ADR-0013).

**Kho ảnh giấy tờ (BR-130):** thêm các biến `CAR_RENTAL_STORAGE_*` và cấu hình giới hạn/hạn URL `CAR_RENTAL_DOCUMENT_*`
từ `.env.example` vào `.env`. Riêng `CAR_RENTAL_STORAGE_SECRET_KEY` phải tự sinh bằng
`openssl rand -hex 32`; không dùng mật khẩu MinIO root, không dán secret vào chat hoặc commit.
Backend dùng tài khoản riêng `car-rental-documents-app`, bucket riêng tư `car-rental-documents`.
Giới hạn mặc định: 5.000.000 byte, 40 triệu pixel, URL upload 5 phút, URL xem 60 giây.
Nạp các biến này vào cả môi trường chạy IntelliJ; backend không tự đọc `.env`.

**Khoá số giấy tờ (BR-130):** đặt `CAR_RENTAL_DOCUMENT_KEY_VERSION=1` trong `.env`.
Chạy `openssl rand -base64 32` **hai lần độc lập**, lưu lần lượt vào
`CAR_RENTAL_DOCUMENT_ENCRYPTION_KEY` và `CAR_RENTAL_DOCUMENT_HASH_KEY`; không dùng lại khoá OTP hay MinIO.
Hai khoá bắt buộc khác nhau, mỗi khoá giải mã Base64 được đúng 32 byte. Thiếu hoặc sai thì backend
không khởi động. Nạp cả ba biến vào run configuration IntelliJ hoặc shell chạy backend.
Giữ nguyên và sao lưu an toàn cặp khoá cùng phiên bản qua restart: mất/đổi khoá sẽ không đọc được
bản mã cũ hoặc đối chiếu hash cũ. Chưa hỗ trợ xoay vòng khoá; không tự tăng phiên bản để thử.
Không gửi khoá vào chat, log hay commit. Test dùng khoá giả riêng, không đọc khoá trong `.env`.

**Tài khoản ngân hàng khách (BR-214):** đặt `CAR_RENTAL_BANK_ACCOUNT_KEY_VERSION=1` và sinh
một khoá mới bằng `openssl rand -base64 32`, lưu vào `CAR_RENTAL_BANK_ACCOUNT_ENCRYPTION_KEY`
trong `.env`. Khoá phải khác hai khoá giấy tờ; nạp cả hai biến vào run configuration IntelliJ
hoặc shell chạy backend. Thiếu/sai khoá thì backend không khởi động. Giữ nguyên, sao lưu an toàn
khoá và phiên bản qua restart; chưa hỗ trợ xoay vòng. Không gửi khoá vào chat/log hoặc commit.
Khách dùng `GET`/`PUT /api/v1/client/accounts/me/bank-account` để xem/thay thế thông tin của mình.
Mã ngân hàng, số tài khoản và tên chủ được mã hoá chung; query có tham số được che cả ở `sql-log`.
Local chỉ dùng tài khoản ngân hàng giả. Collection `postman/task-10-payment.postman_collection.json`
có hướng dẫn và kiểm tra tự động; PUT thay thông tin hiện tại của tài khoản thử.

**Tài khoản công ty nhận cọc (BR-240):** trước khi khởi động backend, đặt ba biến
`CAR_RENTAL_PAYMENT_COMPANY_BANK_CODE`, `CAR_RENTAL_PAYMENT_COMPANY_ACCOUNT_NUMBER` và
`CAR_RENTAL_PAYMENT_COMPANY_ACCOUNT_HOLDER` trong `.env`, rồi nạp file này vào run configuration IntelliJ.
Thiếu/rỗng hoặc có ký tự điều khiển làm startup thất bại. Local chỉ dùng tài khoản **giả**, ví dụ:

```dotenv
CAR_RENTAL_PAYMENT_COMPANY_BANK_CODE=LOCAL-TEST-BANK
CAR_RENTAL_PAYMENT_COMPANY_ACCOUNT_NUMBER=0000123456
CAR_RENTAL_PAYMENT_COMPANY_ACCOUNT_HOLDER=LOCAL TEST COMPANY
CAR_RENTAL_PAYMENT_DECLARED_HOLD_DURATION=PT12H
```

Đơn mới lưu bản sao tài khoản công ty và thời lượng giữ thêm (BR-238, mặc định 12 giờ);
đổi cấu hình rồi restart chỉ áp cho đơn tạo sau đó. `depositTransfer` trong chi tiết đơn cho biết
tài khoản nhận, đúng số cọc và nội dung chuyển là mã đơn. Đơn cũ thiếu bản sao trả `depositTransfer: null`,
vẫn đọc/huỷ được; không tự điền tài khoản hiện tại vào lịch sử. Lấy hướng dẫn không xác nhận đã nhận tiền.
Khách báo đã chuyển bằng `POST /api/v1/client/bookings/{code}/deposit-declarations` khi đơn còn chờ,
còn hạn và đã đăng ký ngân hàng. Cọc chuyển `DECLARED`, hạn mới bằng `depositDeclaredAt` cộng thời lượng
đã đóng băng; chỉ một lần, chưa phải xác nhận đã nhận tiền. GET đơn trả hạn mới; phát lại yêu cầu tạo đơn
vẫn trả hạn ban đầu.

Kế toán ghi khoản thực nhận bằng `POST /api/v1/admin/bookings/{code}/receipts` với `Idempotency-Key`.
Đủ cọc trong hạn chuyển cả đơn và khoá lịch sang `CONFIRMED`. Tiền thừa hoặc tiền nhận sau huỷ
được ghi thành khoản phải hoàn. Xem [API thanh toán](car-rental-docs/vi/api/payment.md) và collection
[payment](postman/task-10-payment.postman_collection.json) để chạy thử theo vai trên dữ liệu local.
Để ghi nhận hoàn tiền, kế toán lấy thông tin chuyển khoản cho khoản phải hoàn, chuyển thủ công rồi
dùng mã bản sao đã nhận khi đánh dấu **Đã hoàn**. Xem [luồng hoàn tiền](car-rental-docs/vi/api/payment.md#chuẩn-bị-chuyển-khoản-hoàn).
Kế toán xem [đơn chờ xác nhận cọc](car-rental-docs/vi/api/booking.md#hàng-chờ-xác-nhận-cọc) và
[khoản chờ hoàn](car-rental-docs/vi/api/payment.md#hàng-chờ-khoản-phải-hoàn) theo từng trang.

**Bảng hạng GPLX (BR-128):** khai báo tại `car-rental.identity.license-classes` trong
`car-rental-api/src/main/resources/application.yml`: `cutover-date` hiện là `2025-01-01`,
`before-cutover` dành cho GPLX cấp trước mốc, `from-cutover` dành cho GPLX cấp đúng hoặc sau mốc.
Mỗi hàng gồm `code` và danh sách `seats`; không gộp hạng trùng tên giữa hai bảng.
Thiếu mốc/bảng, ngày không hợp lệ, hàng trùng hoặc số chỗ không dương làm backend không khởi động.
Bảng hiện là nguồn local theo ADR-0013, chưa có lịch sử hiệu lực; đổi YAML trong JAR cần build và
khởi động lại. Trước khi dùng với khách thật phải xác nhận bảng với người hiểu luật và chuyển nguồn
sang module config. Cờ `automatic_only` thuộc từng GPLX, không suy ra chỉ từ tên hạng.

**Cổng giấy tờ thuê tự lái (BR-106/106b/128/130):** module khác gọi
`identity.api.RentalEligibilityDirectory.requireSelfDriveEligible(accountCode, seats, transmission, tripEnd)`
với tài khoản và thuộc tính xe đã đọc từ nguồn tin cậy. Cổng xét bản VERIFIED đang dùng, kể cả khi bản mới
đang chờ hoặc bị từ chối; kiểm xác minh/hạn CCCD trước, rồi xác minh/hạn GPLX và quyền lái theo hạng/hộp số.
GPLX đang dùng thiếu ngày cấp trả `403 DRIVER_LICENSE_NOT_VERIFIED`, yêu cầu khách nộp lại.
Ngày cấp của bản đang dùng chọn bảng hạng; B1 cấp từ mốc trả `422 DRIVER_LICENSE_CLASS_NOT_SUPPORTED`
khi thuê ô tô. Ngày nộp, ngày kiểm và ngày trả xe không thay thế ngày cấp.
Giấy tờ hết hạn ngày D còn dùng được hết ngày D theo múi giờ ứng dụng (Việt Nam);
`tripEnd` là giờ trả thực tế, không cộng đệm.
Luồng tạo đơn mới của `booking` gọi cổng này để kiểm giấy tờ trước khi giữ chỗ.
Cổng không tự giữ chỗ, tạo đơn hoặc thay việc xác thực/phân quyền của bên gọi.

### 2. Khởi động hạ tầng

**Build provider trước khi chạy Keycloak** (bytecode Java 21, dùng được JDK 25 ở trên):

```bash
cd car-rental-keycloak
./mvnw clean verify
cd ..
```

Trong `.env`, bổ sung đủ khối **Keycloak OTP** từ `.env.example`. Giữ các tham số BR-129 theo mẫu.
Sáu biến secret đang để trống phải được điền riêng; không lấy secret công khai của test:

- `CAR_RENTAL_OTP_HMAC_SECRET`: dùng `openssl rand -base64 32`; giữ nguyên qua restart để không đổi
  khoá HMAC của dữ liệu OTP/hạn mức đã lưu.
- `CAR_RENTAL_KEYCLOAK_READER_SECRET`: dùng một giá trị riêng từ `openssl rand -hex 32`.
- Bốn biến `CAR_RENTAL_LOCAL_*_PASSWORD`: mỗi biến dùng một giá trị riêng từ `openssl rand -hex 16`.
  Đây là mật khẩu tạm, tối thiểu 12 ký tự, phải đổi sau mật khẩu + SMS ở lần đăng nhập đầu (BR-809).

Chỉ chạy các lệnh sinh secret trên máy mình, không dán kết quả vào chat/log chia sẻ hoặc commit.
`CAR_RENTAL_TERMS_VERSION=local-test-v1` chỉ định văn bản **thử**, không phải điều khoản dùng cho khách thật.

```bash
docker compose config --quiet
docker compose up -d
docker compose ps
```

PostgreSQL, Keycloak và MinIO phải cùng hiện trạng thái `(healthy)`.
`config --quiet` kiểm cấu hình mà không in giá trị secret; thiếu biến sẽ báo đúng tên biến.

Khởi tạo bucket giấy tờ riêng tư và quyền cho tài khoản ứng dụng (chạy lại được, không xoá dữ liệu):

```bash
docker compose exec -T minio sh < infra/minio/bootstrap-documents.sh
```

Kết quả: `Private document bucket and application account are ready.` Nếu vừa thêm/đổi biến storage
trên máy đã chạy hạ tầng, chạy `docker compose up -d minio` trước lệnh trên để cập nhật môi trường
container; chỉ restart không cập nhật biến. Không cần `down -v`.
Xem [hướng dẫn MinIO](infra/minio/README.md) về quyền, endpoint và cách kiểm local.

Khách xin URL tại `POST /api/v1/client/document-uploads`, PUT ảnh vào URL ký rồi nộp hai mã AN tại
`POST /api/v1/client/documents`. Dùng collection `postman/task-08b-documents.postman_collection.json`,
thư mục **Part 2 - Submit documents (BR-130)** với token CUSTOMER và Collection Runner.
GPLX nộp mới bắt buộc `issuedOn` dạng `YYYY-MM-DD`, không sau ngày nộp theo giờ Việt Nam hoặc
ngày hết hạn. GPLX lịch sử thiếu ngày cấp vẫn đọc được với `issuedOn: null`; không tự điền ngày đoán.
Ảnh giả và cách đặt working directory Postman ở [hướng dẫn fixture](postman/fixtures/documents/README.md).
Chỉ dùng dữ liệu thử; chi tiết body và mã lỗi ở [API tài khoản và giấy tờ](car-rental-docs/vi/api/identity.md).
Khách xem trạng thái tại `GET /api/v1/client/documents` và `GET /api/v1/client/documents/{documentCode}`.
Danh sách tách bản nộp mới nhất với bản VERIFIED được chọn; không trả số giấy tờ hoặc ảnh.
Trong cùng collection, chạy các folder **Read document status**, **Reject cross-account document reads**
và **Reject staff document status access** bằng token chủ hồ sơ, khách khác, rồi ADMIN tương ứng.

Nhân viên `DOCUMENT_VERIFIER` hoặc `ADMIN` đọc hàng chờ tại
`GET /api/v1/admin/documents?limit=20&offset=0`: chỉ metadata của hồ sơ PENDING, không có số/ảnh.
Trang tối đa 100, vượt giới hạn trả 400; dùng `hasMore` để biết còn trang sau. Trong collection giấy tờ,
chạy các folder **Pending queue** theo thứ tự DOCUMENT_VERIFIER, ADMIN, BRANCH_STAFF, CUSTOMER;
chi tiết token và dữ liệu thử ở [danh mục API](car-rental-docs/vi/api/identity.md).

Nhân viên có vai `DOCUMENT_VERIFIER` hoặc `ADMIN` mở hồ sơ kèm ảnh bằng
`POST /api/v1/admin/documents/{documentCode}/view-sessions` (không body hoặc `{}`).
Mỗi lượt mở ghi một audit đã commit trước khi cấp URL xem ảnh; URL có hạn 60 giây theo cấu hình,
response không cache. Trong collection giấy tờ, chạy lần lượt các folder **View session owner setup
(CUSTOMER)**, **Open view sessions (DOCUMENT_VERIFIER)**, **Open view sessions (ADMIN)** và
**Reject view sessions (BRANCH_STAFF)**. Mỗi folder dùng token đúng vai; script tự tải hai ảnh ngay
bằng URL ký, không gửi bearer tới MinIO và không lưu URL vào biến. Không chia sẻ response/history
chứa giấy tờ; chỉ dùng ảnh và thông tin thử ở local.

`DOCUMENT_VERIFIER` và `ADMIN` quyết định tại `POST /api/v1/admin/documents/{documentCode}/verify`
(không body hoặc `{}`) và `/reject` (JSON gồm `rejectionCode`, `rejectionNote` tuỳ chọn).
Chính chủ không được gọi `verify`, `reject` hoặc `view-sessions`, kể cả có vai xác minh hay ADMIN:
trả `403 ACCESS_DENIED`; nhờ người xác minh khác xử lý. Lượt tự mở bị từ chối không ghi audit mở ảnh.
Xác minh trả `VERIFIED`; từ chối trả `REJECTED` và giữ bản VERIFIED đang dùng. Hồ sơ đã xử lý hoặc
đã bị thay trả `409 DOCUMENT_REVIEW_CONFLICT`. Trong collection giấy tờ, chạy các folder từ
**Review setup (CUSTOMER)** đến **Read final review (CUSTOMER)** theo thứ tự và đúng vai;
[hướng dẫn xác minh/từ chối](car-rental-docs/vi/api/identity.md) ghi đủ body, mã lỗi và các bước Runner.

Compose chỉ mount provider lõi và JAR SMS local, không mount JAR `*-tests.jar`. Nếu chưa build,
mount phải báo thiếu file, không tự tạo thư mục giả mang tên `.jar`. Không đổi image/platform.

Realm `car-rental` được import từ `infra/keycloak/realm-export.json`; các bảng OTP được Liquibase
của Keycloak tạo trong **database `keycloak`**, không thuộc Flyway/backend. Import lúc khởi động
[bỏ qua realm đã tồn tại](https://www.keycloak.org/server/importExport#_importing_a_realm_during_startup):
restart không xoá user, không đặt lại mật khẩu và không áp lại nội dung JSON lên realm cũ.
Nếu local đã có realm `car-rental` từ cấu hình khác, dừng để đối chiếu trước; **không xoá realm hoặc volume**.

#### Cấu hình đăng nhập web trên realm local đã có

Mỗi app khôi phục phiên còn hiệu lực của chính nó khi tải lại trang. Phiên khách cần đã qua OTP
và có bằng chứng đồng ý điều khoản (BR-120/129). Phiên nhân viên cần đã qua mật khẩu và OTP
(BR-809). Sau khi cập nhật cấu hình, đăng nhập đầy đủ một lần từ mỗi app để có phiên mới.

1. Build module `car-rental-keycloak` bằng `mvn package -DskipTests` trong IntelliJ **Run Anything**.
   Từ thư mục gốc, chạy `docker compose up -d --force-recreate keycloak` để nạp provider mới và
   giữ volume hiện có.
2. Mở [Keycloak Admin Console](http://localhost:8080/admin/master/console/), đăng nhập quản trị hạ tầng
   rồi chọn realm **car-rental**. Vào **Authentication → Flows**, dùng **Create flow** tạo hai flow
   loại **Generic** theo bảng. Trong mỗi flow, bấm **Add execution** ở trên cùng để thêm
   **Car Rental Web Client Session** trước và đặt **Alternative**. Dùng **Add sub-flow** để thêm
   subflow loại **Generic**, cũng đặt **Alternative**. Bấm dấu **+** trên dòng subflow → **Add execution**
   để thêm các bước theo đúng thứ tự và đặt từng bước **Required**.

   | Flow | Subflow | Các bước trong subflow |
   |---|---|---|
   | `car-rental-customer-web` | `car-rental-customer-web-login` | **Car Rental Customer SMS and Consent** |
   | `car-rental-employee-web` | `car-rental-employee-web-login` | **Car Rental Employee Password** → **Car Rental Employee SMS** |

3. Vào **Clients → chọn client → Settings**. Đặt **Valid redirect URIs** thành hai giá trị
   `https://oauth.pstmn.io/v1/callback` và callback của app trong bảng. Đặt **Web origins** và
   **Valid post logout redirect URIs** đúng như bảng rồi lưu.

   | Client | Valid redirect URIs, thêm | Web origins | Valid post logout redirect URIs |
   |---|---|---|---|
   | `customer-web` | `http://localhost:5173/auth/callback` | `http://localhost:5173` | `http://localhost:5173/` |
   | `admin-web` | `http://localhost:5174/auth/callback` | `http://localhost:5174` | `http://localhost:5174/` |

4. Trong **Advanced → Authentication flow overrides → Browser Flow**, chọn `car-rental-customer-web`
   cho client `customer-web` và `car-rental-employee-web` cho client `admin-web`. Lưu rồi mở lại
   từng client để kiểm. Browser flow mặc định của realm và binding của `mobile` giữ theo
   [realm export](infra/keycloak/realm-export.json).

Realm tạo mới từ file export đã có các cấu hình trên. Có thể đối chiếu cách thêm subflow trong
[Keycloak Server Administration Guide](https://www.keycloak.org/docs/latest/server_admin/index.html#creating-flows).

**Phiên đăng nhập local và Postman.** Realm local dùng phiên tối đa **30 ngày** và thời gian
không hoạt động tối đa **30 ngày**. Access token chỉ **5 phút**; Postman dùng refresh token để lấy
access token mới, không phải token vô thời hạn. Phiên client kế thừa realm (`clientSessionIdleTimeout=0`,
`clientSessionMaxLifespan=0`); giữ xoay refresh token (`revokeRefreshToken=true`, `refreshTokenMaxReuse=0`).
Refresh không vượt hạn 30 ngày tính từ lúc bắt đầu phiên; logout/thu hồi phiên cũng có thể làm token mất hiệu lực.
Đây là cấu hình tiện kiểm thử với dữ liệu giả, **không mang sang môi trường thật**.

Realm đã tồn tại cần áp một lần bằng quản trị hạ tầng ở
`http://localhost:8080/admin/master/console/` → chọn **car-rental**:

1. **Realm settings → Sessions:** SSO Session Idle và SSO Session Max đều **30 Days**.
   Client Session Idle và Client Session Max để **0** (kế thừa realm). Save rồi tải lại để kiểm.
2. **Realm settings → Tokens:** Access Token Lifespan **5 Minutes**. Giữ Revoke Refresh Token **On**,
   Refresh Token Max Reuse **0**. Không đổi Implicit Flow, offline session hoặc phiên Remember Me.
3. **Clients → admin-web/customer-web → Advanced:** không đặt timeout riêng ngắn hơn realm.
   Export được commit không đặt override cho hai client này. Nếu local có override thì đối chiếu trước.
4. Không cần restart hay xoá volume. Token đã hết hạn không sống lại: đăng nhập mới **một lần cho mỗi
   tài khoản thử** sau khi áp cấu hình. Không xuất hoặc chia sẻ token.

Trong Postman desktop, tại Authorization của folder, dùng OAuth 2.0 / Authorization Code with PKCE:

- Đặt Token Name dễ nhận ra, ví dụ `LOCAL-CUSTOMER-A`, `LOCAL-ADMIN`, `LOCAL-VERIFIER`, `LOCAL-STAFF`;
  nếu có hai CUSTOMER thì mỗi người một tên. Đăng nhập đúng người rồi **Use Token**.
- Bật **Auto-refresh Token** (hoặc Auto-refresh access token). Trong Manage Tokens phải có refresh token;
  nếu không có, lấy lại bằng luồng PKCE. Giữ token trong kho token của Postman, không copy sang Bearer
  tĩnh, environment, collection hoặc file JSON. Tắt Share Token cho token thử cá nhân.
- Khi chuyển folder, chọn token đã lưu đúng người và đúng client trong Current Token/Available Tokens;
  không cần Get new access token mỗi lần. Token `customer-web` không dùng thay cho `admin-web` và ngược lại.
- Khi gửi tay, Postman tự refresh trước request. Trước khi chạy Runner, có thể bấm **Refresh** để lấy
  token mới mà không nhập lại mật khẩu/OTP; không giả định mọi chế độ Runner/CLI đều tự refresh.
  Scheduled runs, monitors, Postman CLI và Newman không hỗ trợ auto-refresh như gửi tay.
- Refresh token chỉ dùng một lần: không sao chép cùng refresh token sang nhiều công cụ chạy song song.
  Nếu phiên hết hạn/đã bị thu hồi hoặc báo `invalid_grant`, lấy token mới bằng đăng nhập đầy đủ.

Nguồn: [Postman OAuth refresh](https://learning.postman.com/docs/use/send-requests/authorization/oauth-20/#refreshing-an-oauth-20-token),
[Keycloak session timeouts](https://www.keycloak.org/docs/latest/server_admin/index.html#_timeouts).

**Chống đoán mật khẩu nhân viên (BR-809).** Realm mới import bật khoá tạm: 5 lần sai → 15 phút,
mỗi nhóm 5 lần sai tăng thêm 15 phút, trần 1 giờ; không khoá vĩnh viễn. OTP vẫn dùng giới hạn riêng
BR-129. Đăng nhập nhân viên thành công **đầy đủ mật khẩu + SMS** xoá bộ đếm; chỉ hết thời gian khoá
không xoá bộ đếm. Mặc định Keycloak 26.7.2 đặt `maxDeltaTimeSeconds=43200`: nếu lần sai tiếp theo
cách lần sai trước **hơn 12 giờ**, bộ đếm được đặt lại rồi tính lần sai mới là 1.

Để áp lên realm local **đã tồn tại**, không import đè, không xoá volume và không cần restart:

1. Vào `http://localhost:8080/admin/master/console/`, đăng nhập bằng quản trị hạ tầng đã tạo từ `.env`.
   Chọn realm **car-rental**, không sửa realm `master`. ADMIN nghiệp vụ chỉ có quyền quản lý người dùng,
   không có `manage-realm`; không cấp thêm quyền này chỉ để làm bước cấu hình.
2. Mở **Realm settings → Security defenses → Brute force detection**, đặt các giá trị sau rồi **Save**:

   | Trường giao diện | Giá trị | Thuộc tính realm |
   |---|---|---|
   | Brute Force Mode | Lockout temporarily | `bruteForceProtected=true`, `permanentLockout=false` |
   | Max login failures | 5 | `failureFactor=5` |
   | Wait increment | 15 Minutes (900 giây) | `waitIncrementSeconds=900` |
   | Max wait | 1 Hour (3600 giây) | `maxFailureWaitSeconds=3600` |

3. Giữ các tham số khác ở mặc định Keycloak: strategy **Multiple**, failure reset **12 Hours**,
   quick login check **1000 ms**, minimum quick login wait **1 Minute**,
   `maxTemporaryLockouts=0`, `maxSecondaryAuthFailures=0`. Nếu realm cũ khác các giá trị này,
   đối chiếu trước khi tiếp tục; không coi restart là đã áp cấu hình.
4. Tải lại trang, kiểm các giá trị đã lưu. Thay đổi có hiệu lực ngay và tồn tại qua restart.

Quick-login là bảo vệ mặc định bổ sung: hai lần sai cách nhau dưới 1 giây có thể bị khoá 60 giây
ngay trước ngưỡng 5 lần. Khi kiểm ngưỡng 5 lần bằng tay, giãn mỗi lần sai ít nhất 2 giây.

**ADMIN mở khoá sớm:** vào `http://localhost:8080/admin/car-rental/console/`, đăng nhập ADMIN bằng
mật khẩu + OTP; chọn **Users → nhân viên cần mở → Details → Temporarily locked**, chuyển sang **Off**.
Tải lại để kiểm trạng thái đã hết khoá, rồi nhân viên đăng nhập lại bằng cả hai yếu tố.
Không đổi mật khẩu, không xoá user, không dùng **Unlock all users**. Thao tác này chỉ xoá khoá/bộ đếm
mật khẩu của người được chọn, **không** xoá hạn mức OTP BR-129.

Khi build lại JAR hoặc đổi biến môi trường, từ gốc repo chạy `docker compose up -d --force-recreate keycloak`
để nạp lại đúng file mount/cấu hình. Không dùng `down -v`. `docker compose restart` không cập nhật biến
môi trường mới. Đổi các biến mật khẩu/secret import sau lần đầu không đổi credential đang lưu trong realm.

Thông tin các flow, tài khoản thử và cách kiểm provider: [Keycloak provider](car-rental-keycloak/README.md).
Backend xác minh access token của realm bằng chữ ký RS256, issuer, audience `car-rental-api` và hạn dùng.
Gửi token qua header `Authorization: Bearer <access-token>`; không truyền qua query, cookie hoặc form.
`/api/v1/public/**` và `GET /actuator/health` không cần token; `/api/v1/client/**` cần vai `CUSTOMER`;
`/api/v1/admin/**` cần vai nhân viên và token của client `admin-web` (mật khẩu + OTP).
Thiếu/token sai trả `401 UNAUTHENTICATED`; token hợp lệ nhưng sai quyền namespace trả `403 ACCESS_DENIED`.
Backend không lưu phiên đăng nhập. Tạo chi nhánh chỉ cho ADMIN, kiểm trong use case theo BR-810.
Đọc chi nhánh quản trị chỉ cho ADMIN (mọi chi nhánh) hoặc STAFF/MANAGER (chi nhánh mình);
nhân viên chưa gán chi nhánh nhận `403 STAFF_BRANCH_REQUIRED`, đọc chéo nhận `403 ACCESS_DENIED`.
Tạo xe chỉ cho ADMIN ở mọi chi nhánh hoặc STAFF/MANAGER ở chi nhánh mình;
STAFF gửi kèm giá trong yêu cầu hợp lệ nhận `403 ACCESS_DENIED`, không bỏ qua giá.
Gửi duyệt xe chỉ cho ADMIN ở mọi chi nhánh hoặc STAFF/MANAGER ở chi nhánh mình;
xe khác chi nhánh bị chặn trước kiểm trạng thái. Xe đúng quyền vẫn phải ở DRAFT để gửi duyệt.
Duyệt xe chỉ cho ADMIN hoặc MANAGER của chi nhánh có xe; STAFF không được duyệt.
Người đủ quyền vẫn phải đáp ứng trạng thái chờ duyệt, giấy tờ còn hạn và đã có giá ngày.
Đọc xe quản trị chỉ cho ADMIN (mọi xe) hoặc STAFF/MANAGER (xe của chi nhánh mình);
chưa gán chi nhánh nhận `403 STAFF_BRANCH_REQUIRED`, đọc chéo hoặc sai vai nhận `403 ACCESS_DENIED`.
Đổi giá ngày chỉ cho ADMIN hoặc MANAGER của chi nhánh có xe; STAFF không được đổi giá.
Giá phải dương, nguyên VND và chia hết cho 1.000; cập nhật không đổi trạng thái hay báo giá cũ.
Chỉ dùng dữ liệu giả ở local, không dùng bản này với dữ liệu thật.
Báo giá chỉ cho CUSTOMER đã tạo nó đọc và dùng để đặt xe (BR-122); mã của người khác trả
`404 QUOTE_NOT_FOUND`. Báo giá cũ chưa có chủ cũng bị từ chối — xin báo giá mới, không gán chủ cho lịch sử.
Kiểm quyền bằng folder **Part 2 - Quote ownership (BR-122)** trong
[collection booking](postman/task-09-booking.postman_collection.json): chạy riêng A → B → C → D;
A dùng ADMIN, B/D cùng khách A, C khách B khác A. Chọn token tại từng folder; mã tài nguyên được truyền tự động.
Kiểm bằng thư mục `Part 3 - Backend namespace security` trong
[collection identity](postman/task-08a-identity.postman_collection.json), environment `Car Rental - Local`.
Các request OAuth2 dùng **Get New Access Token → Use Token**, không copy token vào file hay bật đồng bộ token.

Đọc tài khoản của chính mình bằng `GET /api/v1/client/accounts/me` (khách) hoặc
`GET /api/v1/admin/accounts/me` (nhân viên); hợp đồng ở [API tài khoản](car-rental-docs/vi/api/identity.md).
Thư mục `Part 3 - Current account` trong collection identity tự lưu mã khách và nhân viên vào biến
collection. Nhân viên chưa gán chi nhánh vẫn lấy được mã `TK-<6>` qua `/me`; đây không phải quyền
thao tác chi nhánh. Chỉ dùng dữ liệu thử, không export token hoặc response chứa thông tin thật vào Git.

ADMIN gán chi nhánh bằng `PUT /api/v1/admin/accounts/{accountCode}/branch`, body chứa `branchCode`.
Thư mục `Part 3 - Staff branch assignment` trong collection lấy mã STAFF qua `/me`, tạo chi nhánh
thử rồi gán. Chọn đúng token ADMIN/STAFF theo mô tả từng request. Chạy lại thư mục này tạo chi nhánh
thử mới và thay bản gán của nhân viên thử; vai đích được đọc từ Keycloak, không gửi trong body.

Backend tra vai hiện tại bằng client chỉ đọc `identity-reader`. Bổ sung vào `.env`:

```dotenv
CAR_RENTAL_KEYCLOAK_BASE_URL=http://localhost:8080
CAR_RENTAL_KEYCLOAK_REALM=car-rental
CAR_RENTAL_KEYCLOAK_READER_CLIENT_ID=identity-reader
```

Cổng trong URL phải khớp `KEYCLOAK_PORT`. Backend dùng lại `CAR_RENTAL_KEYCLOAK_READER_SECRET`
đã khai báo ở trên; phải khớp credential đang lưu trong realm, không sinh lại mỗi lần chạy.
Thiếu cấu hình làm backend dừng ngay khi khởi động; lỗi kết nối/quyền client lúc đọc vai không được
coi như người dùng không tồn tại. Kết nối có timeout, không đi theo redirect, không cache vai.

### 3. Nạp biến môi trường

```bash
set -a
. ./.env
set +a
```

`set -a` làm cho các biến đọc từ `.env` được export sang tiến trình Spring Boot. `set +a` đưa shell
trở lại chế độ bình thường.

### 4. Chạy backend

```bash
cd car-rental-api
./mvnw spring-boot:run
```

Backend sử dụng cổng `CAR_RENTAL_API_PORT` trong `.env`. Giá trị local mẫu là `8081`.

Mở terminal thứ hai và kiểm tra:

```bash
curl --fail --silent --show-error \
  http://127.0.0.1:8081/actuator/health
```

Ứng dụng đã sẵn sàng khi response có trạng thái tổng thể `UP` và component `db` cũng có trạng thái
`UP`.

Để dừng môi trường, nhấn `Ctrl+C` tại terminal chạy backend, sau đó từ thư mục gốc chạy:

```bash
docker compose down
```

Không thêm `--volumes` nếu muốn giữ dữ liệu PostgreSQL và MinIO.

### Chạy backend bằng IntelliJ IDEA

1. Khởi động hạ tầng bằng `docker compose up -d`.
2. Mở `car-rental-api/pom.xml` dưới dạng Maven project và chọn JDK 25 hoặc mới hơn.
3. Chạy class `com.carrental.CarRentalApplication`.
4. Mở **Run → Edit Configurations** và chọn cấu hình vừa tạo.
5. Đặt **Working directory** thành `$PROJECT_DIR$/car-rental-api`.
6. Đặt **Use classpath of module** thành `car-rental-api`.
7. Tại **Environment variables**, chọn **Browse for .env files and scripts**, rồi chọn
   `$PROJECT_DIR$/.env`.
8. Không bật **Store as project file** vì `.idea/` không được commit.
9. Chạy lại bằng **Run** hoặc **Debug**.

### Đặc tả OpenAPI ở local

OpenAPI mặc định tắt. Để bật trong IntelliJ, điền `local` vào **Active profiles** của cấu hình Spring
Boot hoặc thêm `--spring.profiles.active=local` vào **Program arguments** của cấu hình Application.
Để bật từ terminal, sau khi nạp `.env` ở thư mục gốc, chạy trong `car-rental-api`:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Đặc tả JSON ở [localhost:8081/v3/api-docs](http://localhost:8081/v3/api-docs) khi dùng cổng local
mặc định. Bỏ profile `local` và khởi động lại để tắt. Có thể dùng collection
[Task 11 — OpenAPI](postman/task-11-frontend-foundation.postman_collection.json) để kiểm qua Postman.

Bản đặc tả dùng để sinh kiểu frontend nằm tại `car-rental-api/openapi/openapi.json`. Sau khi đổi hợp
đồng REST, bật Docker và dùng IntelliJ **Run Anything** với module `car-rental-api` để cập nhật bản này
từ ứng dụng test:

```
mvn -Dtest=OpenApiContractIntegrationTest -Dopenapi.update=true test
```

Xem diff của đặc tả trước khi commit. Lượt kiểm thông thường tự so sánh đặc tả sinh từ code với file
đã lưu và báo đường dẫn JSON bị lệch.

### Workspace frontend

Từ thư mục gốc, dùng Node.js phiên bản trong `.nvmrc` và pnpm phiên bản trong `package.json`.
Nếu dùng nvm, chạy `nvm install` và `nvm use` tại thư mục gốc. Cài pnpm bằng
`npm install --global pnpm@11.25.0`, rồi kiểm tra phiên bản bằng `node --version` và `pnpm --version`.

```bash
pnpm install --frozen-lockfile
pnpm generate:api
```

`pnpm generate:api` đọc `car-rental-api/openapi/openapi.json` đã lưu trong repo và sinh kiểu vào
`web-shared/src/api/generated/schema.ts`. Chạy lại lệnh này sau khi cập nhật đặc tả.
`pnpm check:api` kiểm kiểu đã sinh còn khớp đặc tả. Các kiểm tra workspace chạy bằng
`pnpm typecheck`, `pnpm lint`, `pnpm format:check`, `pnpm test` và `pnpm build`.

Khi Keycloak và backend đã chạy, mở hai Terminal tại thư mục gốc. Chạy mỗi lệnh ở một Terminal:

```bash
pnpm --filter @car-rental/customer-web dev
```

```bash
pnpm --filter @car-rental/admin-web dev
```

Nếu terminal chưa có lệnh `pnpm`, dùng `npm exec --yes --package=pnpm@11.25.0 -- pnpm`
thay cho phần `pnpm` đầu lệnh. Vite dùng `CAR_RENTAL_API_PORT` từ `.env` để chuyển tiếp `/api`
sang backend ở máy local. Địa chỉ Keycloak và tên realm lấy từ `CAR_RENTAL_KEYCLOAK_BASE_URL` và
`CAR_RENTAL_KEYCLOAK_REALM`; cấu hình mẫu tương ứng là `http://localhost:8080` và `car-rental`.
Nếu realm đã có từ trước, cập nhật [flow, redirect URI và origin](#cấu-hình-đăng-nhập-web-trên-realm-local-đã-có)
trước khi mở app. Mở app bằng hostname `localhost` đã đăng ký với Keycloak.

- [App khách](http://localhost:5173/) mở trang **Tìm xe** công khai. Dùng vị trí của bạn hoặc đặt ghim
  trên bản đồ, chọn ngày giờ thuê theo giờ Việt Nam rồi bấm **Tìm xe**. Bỏ trống bán kính để dùng
  mặc định của backend. Khi bấm **Xem giá**, khách chưa đăng nhập được đưa qua Keycloak và quay lại
  đúng xe cùng bộ lọc. Trang **Tài khoản** đọc `/api/v1/client/accounts/me`.
- Bản đồ khi chạy dev lấy tile và dòng ghi nguồn từ `customer-web/config/map.local.json`. Có thể
  đổi cả ba giá trị bằng `CAR_RENTAL_MAP_TILE_URL`, `CAR_RENTAL_MAP_ATTRIBUTION` và
  `CAR_RENTAL_MAP_ATTRIBUTION_URL` trong `.env` ở gốc repo. Bản build dùng các biến cấu hình này
  để bật tile. Dùng cấu hình tile công khai không chứa thông tin bí mật.
- Trong app khách, mở **Giấy tờ** để nộp hai mặt CCCD và GPLX, xem bản nộp mới nhất và cập nhật trạng thái.
  MinIO local phải chạy để trình duyệt tải ảnh bằng liên kết ký. Với HEIC, nếu trình duyệt không hiển thị
  ảnh xem trước, khách vẫn có thể nộp tệp đã chọn. Dùng ảnh giả trong `postman/fixtures/documents/`
  khi thử local. Mở **Ngân hàng** để xem hoặc cập nhật tài khoản nhận hoàn tiền.
- [App nhân viên](http://localhost:5174/) đăng nhập bằng tài khoản nhân viên đã được cấp, mật khẩu
  và OTP rồi thấy thông tin từ `/api/v1/admin/accounts/me`. Mật khẩu tạm vẫn phải đổi khi được yêu cầu.
  Tài khoản chỉ có vai khách bị từ chối trên luồng nhân viên.
- Dùng OTP thử từ log Keycloak, có thể xem bằng `docker compose logs --tail=100 keycloak` ở thư mục gốc.
  Đối chiếu SMS của lượt đăng nhập đang mở và chỉ dùng tài khoản thử.
- Tải lại trang khi phiên của client còn hiệu lực để kiểm app khôi phục đúng trang đang mở. Trong
  DevTools, xem **Application → Local Storage** và **Session Storage** của app để xác nhận không có
  access token, ID token hay refresh token. App khách lưu tạm đường dẫn nội bộ trong Session Storage
  để quay lại sau xác thực và xoá đường dẫn đã dùng.
- Bấm **Đăng xuất** để về trang công khai của app khách hoặc trang đăng nhập của app nhân viên. Từ
  Console của app khách, chạy
  `await fetch("/api/v1/client/accounts/me").then(response => response.status)`, mong đợi `401`.
  Với app nhân viên, thay đường dẫn bằng `/api/v1/admin/accounts/me`.

### Log

Theo [security-guideline §3](car-rental-docs/vi/architecture/security-guideline.md#3-dữ-liệu-nhạy-cảm),
**SQL kèm tham số chỉ được bật với dữ liệu local giả**, không ở môi trường có dữ liệu thật.
Không chia sẻ log chưa kiểm tra thông tin nhạy cảm; môi trường thật cần chốt cấm profile `sql-log`.

**Bật/tắt SQL log**

Mặc định app và test không bọc datasource bằng P6Spy, không có SQL log/caller.
Nạp biến môi trường theo hướng dẫn chạy local bên trên, rồi từ `car-rental-api/` bật riêng cho app:

```bash
./mvnw -Dspring-boot.run.profiles=sql-log spring-boot:run
```

IntelliJ: **Run → Edit Configurations → cấu hình backend → Program arguments**, thêm
`--spring.profiles.active=sql-log`, rồi khởi động lại. Không chạy hai backend cùng cổng.
Tắt: bỏ argument đó, hoặc dừng app dòng lệnh rồi chạy `./mvnw spring-boot:run` không kèm profile.
**Không đặt `SPRING_PROFILES_ACTIVE=sql-log` trong shell hay `.env`**: chạy `./mvnw clean verify`
từ shell đã nạp biến đó sẽ đưa cả bộ test qua proxy. Nếu đã export, bỏ cấu hình nguồn và
`unset SPRING_PROFILES_ACTIVE` trước khi chạy test thông thường; khởi động lại app để đổi mode.

**Tìm request bằng requestId và api**

Lấy `X-Request-Id` từ response rồi tìm ID đó trong console IntelliJ. Mỗi sự kiện log của request
có tiền tố như dưới, dù không bật `sql-log`; request không phát log thì không có dòng để tìm:

```text
[requestId=local-check-123] [api=GET /api/v1/admin/branches/CN-ABC123]
```

Server dùng lại đúng một ID client khớp `[A-Za-z0-9-]{1,64}`; thiếu/không hợp lệ thì sinh UUID.
`api` chỉ gồm method + path, không query string, body hay header; control characters được escape.
Nhãn MDC tối đa 512 đơn vị UTF-16 sau escape, gồm `[truncated]` nếu bị cắt; không cắt dở
Unicode/escape, không đổi URI thật. Redispatch giữ ID/nhãn ban đầu; MDC không tự truyền sang thread tự tạo.
Tiền tố áp cho mỗi **sự kiện**, không lặp trên từng dòng SQL/stack trace. Ngoài context, cụm rỗng được ẩn.

**Đọc SQL và caller**

Khi bật `sql-log`, P6Spy in SQL đã thay tham số, thời gian JDBC (không phải tổng thời gian HTTP)
và caller trong → ngoài. Ví dụ minh họa dưới lược timestamp/PID/thread; ID, ms và số dòng có thể khác:

```text
INFO [requestId=local-check-123] [api=GET /api/v1/admin/branches/CN-ABC123] p6spy : SQL (2 ms):
caller: branch.adapter.out.persistence.BranchReadAdapter.findByCode(BranchReadAdapter.java:75) ← branch.application.service.BranchQueryService.get(BranchQueryService.java:40) ← branch.adapter.in.rest.admin.AdminBranchController.get(AdminBranchController.java:117)
-- Đọc chi tiết chi nhánh theo mã nghiệp vụ.
-- Tách vị trí thành vĩ độ và kinh độ để ánh xạ sang BranchDetail.
SELECT
    b.id,
    b.code,
    b.name,
    b.address,
    public.ST_Y(CAST(b.location AS public.geometry)) AS latitude,
    public.ST_X(CAST(b.location AS public.geometry)) AS longitude
FROM branch.branch AS b
WHERE b.code = 'CN-ABC123';
```

Caller giữ package/module, chỉ bỏ `com.carrental.`; tối đa 12 frame, dư có `← [truncated]`.
Không có frame ứng dụng thì `caller: -`; loại proxy/CGLIB và tầng log. Hai service cùng tên
được phân biệt bằng module. SQL giữ xuống dòng sau `--`; không dùng `sqlSingleLine`.
Đây chỉ là hiển thị: JDBC vẫn bind tham số, không nối SQL nghiệp vụ. Giới hạn `api` không cắt SQL.

SQL giấy tờ chạy trong phạm vi bảo vệ chỉ in `[REDACTED sensitive SQL]` thay nội dung SQL,
kể cả với `sql-log`; vẫn có thời gian và caller. JDBC DEBUG/TRACE trong phạm vi này bị chặn.
Lỗi JDBC giấy tờ chỉ giữ loại lỗi, SQLSTATE, tên constraint và vị trí stack, không giữ message/row gốc.

**Đọc lỗi HTTP 500 và lỗi job**

Mỗi lỗi có một sự kiện ERROR: `Failure summary:` đứng trước stack trace nguyên bản. Ví dụ giả lập
lỗi kết nối (lược timestamp/PID/thread/logger; không phải lỗi hiện tại của hệ thống):

```text
ERROR [requestId=local-check-123] [api=GET /api/v1/admin/branches/CN-ABC123] Failure summary: rootType="java.net.ConnectException" rootMessage="Connection refused" source="-" method="GET" path="/api/v1/admin/branches/CN-ABC123" requestId="local-check-123" api="GET /api/v1/admin/branches/CN-ABC123"
```

`rootType/rootMessage` mô tả nguyên nhân sâu nhất; `source` là frame `com.carrental` đầu tiên của
chính nguyên nhân đó, dạng `Class.method(File.java:dòng)`, không có thì `-`. `method/path` không có query.
Ký tự điều khiển trong tóm tắt được escape; stack trace không đổi để IntelliJ bấm tới code.
Response 500 chỉ có `INTERNAL_ERROR` và thông điệp chung, không lộ class, số dòng hay SQL.

Job `@Scheduled` có `requestId=job-<UUID>` mới mỗi lượt và `api=Class.method` trong cả SQL lẫn log lỗi.
Khi job lỗi, `method/path` là `-`; vẫn ghi stack trace và tiếp tục lượt định kỳ sau, không ghi lỗi hai lần:

```text
ERROR [requestId=job-7ea10e02-1f17-443a-bfa2-dc228d25d847] [api=BookingHoldExpiryScheduler.sweep] Failure summary: rootType="java.net.ConnectException" rootMessage="Connection refused" source="-" method="-" path="-" requestId="job-7ea10e02-1f17-443a-bfa2-dc228d25d847" api="BookingHoldExpiryScheduler.sweep"
```

**Quan sát và kiểm tra**

Postman: import [SQL Caller](postman/task-sql-caller.postman_collection.json), chọn [Car Rental - Local](postman/local.postman_environment.json); collection có mô tả và `pm.test`, đối chiếu log bằng ID response.
Kiểm profile với dữ liệu giả trong PostgreSQL Testcontainers (Docker Desktop hoạt động), từ `car-rental-api/`:

```bash
./mvnw -Dspring.profiles.active=sql-log '-Dtest=SqlLoggingIntegrationTest,SqlCallerFlowIntegrationTest,BookingHoldExpirySchedulerTest,ReservationWriteAdapterIntegrationTest,ReservationHoldIntegrationTest,ReservationDeadlockIntegrationTest,ReservationInsertRetryTest,ReservationHoldConcurrencyIntegrationTest' test
```

Kỳ vọng `BUILD SUCCESS`, không failure/error. Ca cố tình gây lỗi có thể in ERROR/stack trace dù test xanh.
Suite thông thường dùng `./mvnw clean verify` **không bật profile**; không cần xóa volume local.

### Gọi lịch xe từ module khác

Tiêm `com.carrental.availability.api.AvailabilityDirectory` để giữ chỗ, khóa vận hành,
chuyển trạng thái hoặc tìm xe bận. Đây là cổng nội bộ, không có REST endpoint riêng.
Chỉ import các kiểu thuộc `availability.api`; không gọi trực tiếp use case hoặc persistence.

Khoảng truyền vào `hold` và `findBusyVehicleIds` chưa cộng đệm; truyền đệm riêng để availability
áp dụng đúng một lần. Bên gọi không chọn TTL. Các chuyển trạng thái dùng mã reservation `KL-<6>`,
không dùng mã đơn. Kết quả tra cứu rảnh không bảo đảm giữ được chỗ sau đó: PostgreSQL vẫn quyết
định xung đột khi ghi. Các thao tác ghi tham gia transaction bên gọi, không tự commit độc lập.

### Job nhả giữ chỗ quá hạn

Theo BR-103, backend tự chuyển `HELD` thành `RELEASED` khi `hold_expires_at` đã đến hạn.
Job luôn được đăng ký, không có công tắc tắt; dùng `applicationClock` chung và không tính lại TTL từ cấu hình hiện tại.
Với đơn chờ trả cọc, job chuyển đơn thành `CANCELLED`, ghi lịch sử `HOLD_EXPIRED` với tác nhân hệ thống,
ghi khoản phải hoàn nếu đã nhận tiền, và nhả giữ chỗ trong cùng transaction của dòng đó (BR-215, BR-239).

Nhịp chạy lấy từ `car-rental.availability.hold-sweep-interval`
(`CAR_RENTAL_HOLD_SWEEP_INTERVAL`, mặc định `PT30S`). Job đợi một nhịp sau khởi động;
sau mỗi lượt kết thúc mới đợi tiếp một nhịp, không chạy bù dồn các lượt bị chậm.
Nhịp phải lớn hơn không. Đây là cấu hình vận hành, không đi qua port chính sách TTL.

`BookingHoldExpiryScheduler` xử lý mỗi dòng bằng transaction riêng. Câu ghi kiểm lại trạng thái
và hạn đã lưu, nên hai instance hoặc khách huỷ cùng lúc chỉ có một lịch sử chuyển trạng thái.
Dòng lỗi rollback cả đơn, lịch sử, khoản phải hoàn và nhả chỗ. Log có `Failure summary:`, mã đơn/hold, `job-UUID`
và tên job. Các dòng khác vẫn tiếp tục, dòng lỗi được thử lại ở lượt sau. Lỗi đọc danh sách
được scheduler ghi nhận và thử lại lượt định kỳ sau.

Job quét cả đơn chờ quá hạn lẫn hold quá hạn: đơn local có hold đã nhả vẫn được đóng lại;
hold độc lập chưa có đơn vẫn được dọn. Không ghi đè hold đã xác nhận hoặc lịch sử đã có.

Test đặt `car-rental.availability.hold-sweep-interval=PT24H`
trong `src/test/resources/application.properties`. Job vẫn được đăng ký, nhưng độ trễ ban đầu
cũng là 24 giờ nên không tự sửa fixture trong thời gian chạy suite thông thường.
File này không được đóng gói vào ứng dụng local. Các test expiry gọi use case chủ động;
`BookingHoldExpirySchedulerTest` dùng context riêng để kiểm đăng ký job, nhịp chạy,
độ trễ ban đầu và khả năng tiếp tục sau lỗi. Cấu hình công tắc cũ không còn tác dụng.
Không thêm biến bắt buộc vào `.env`.

## Bước tiếp theo

Lát cắt dọc đầu tiên: **tìm xe → báo giá → đặt xe → giữ chỗ → trả cọc**. Đã xong tìm xe và cơ chế giữ
chỗ. Thứ tự còn lại theo [ADR-0012](car-rental-docs/vi/decisions/adr-0012-vertical-slice-delivery.md)
(mục "Làm rõ 08/10/2026"): chốt BR-218 → `pricing` → `identity` → `booking` → `payment` →
`customer-web`.
