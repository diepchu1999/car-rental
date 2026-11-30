# Database Guideline

> Nền: ADR-0003 (Native SQL) · ADR-0005 (ràng buộc loại trừ) · ADR-0007 (PostGIS) ·
> ADR-0008 (schema per module) · ADR-0013 (cấu hình theo thời gian) · ADR-0015 (bằng chứng bất biến).

## 1. Extension bắt buộc

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;   -- ràng buộc loại trừ (ADR-0005)
CREATE EXTENSION IF NOT EXISTS postgis;      -- tìm kiếm theo vị trí (ADR-0007)
CREATE EXTENSION IF NOT EXISTS pgcrypto;     -- hash số định danh
```

`btree_gist` là **bắt buộc**, không tuỳ chọn: ràng buộc loại trừ cần so sánh `=` trên `bigint` cùng
`&&` trên `tstzrange` trong một index GIST, và chỉ `btree_gist` cho phép điều đó.

## 2. Khoá chính và mã nghiệp vụ

- Khoá chính là `BIGINT GENERATED ALWAYS AS IDENTITY`. Không dùng UUID làm khoá chính.
- Mỗi aggregate có thêm **mã nghiệp vụ** duy nhất dùng trên URL. **Không đưa khoá chính số lên URL** —
  số tuần tự mời người ta dò, và đây là hệ thống có nhiều bên cùng nhìn vào một đơn.

| Aggregate | Mẫu mã | Ví dụ |
|---|---|---|
| Tài khoản | `TK-<6>` | `TK-4QW8ZP` |
| Chi nhánh | `CN-<6>` | `CN-3TR7WK` |
| Xe | `XE-<6>` | `XE-8KQ4M2` |
| Khoá lịch | `KL-<6>` | `KL-5HV2QN` |
| Giấy tờ khách (một lần nộp) | `GT-<6>` | `GT-7PZ2KD` |
| Lượt tải ảnh giấy tờ | `AN-<6>` | `AN-3WQ9TL` |
| Khoản tiền (đã nhận, phải hoàn, đã hoàn) | `TT-<yymm>-<8>` | `TT-2611-4M2XK9PQ` |
| Báo giá | `BG-<yymm>-<6>` | `BG-2610-7QW3ZR` |
| Đơn thuê | `DT-<yymm>-<6>` | `DT-2608-3XK9PQ` |
| Thanh toán | `TT-<yymm>-<8>` | `TT-2608-4M2XK9PQ` |
| Biên bản bàn giao | `BB-<yymm>-<6>` | `BB-2608-1AB2CD` |
| Hợp đồng dài hạn | `HD-<yymm>-<6>` | `HD-2608-7QW3ZR` |
| Chi trả đối tác | `CT-<yymm>-<6>` | `CT-2608-5NM8XV` |

Mã sinh ở tầng application, có ràng buộc `UNIQUE`.

**Ngoại lệ — tham chiếu dùng một lần:** thứ không phải aggregate, chỉ để buộc một thao tác sau vào đúng dữ liệu
đã hiển thị trước đó (ví dụ bản sao tài khoản đích khi hoàn tiền, Task 10), được dùng **UUID ngẫu nhiên** làm
tham chiếu công khai. Khoá chính vẫn là `BIGINT`; UUID không đoán được nên không mời dò.

Khoá lịch không kèm `<yymm>` dù là dữ liệu giao dịch: bản ghi đã mang sẵn `period`, nên tháng tạo
không cho người đọc thêm thông tin gì.

## 3. Migration
Flyway. Mọi thay đổi qua migration, **không sửa file đã chạy**, đặt tên có tiền tố module:

```text
V001__extensions_and_schemas.sql
V002__identity_tables.sql
V003__branch_tables.sql
V004__vehicle_tables.sql
V005__availability_tables.sql
V006__availability_exclusion_constraints.sql
V007__config_tables.sql
V008__pricing_tables.sql
V009__booking_tables.sql
```

SQL luôn ghi rõ schema: `booking.booking`, không phải `booking`.
Tên bảng không lặp tên schema: `vehicle.vehicle`, không phải `vehicle.vehicle_vehicle`.

---

## 4. Bảng khoá lịch — phần quan trọng nhất tài liệu này

Mọi lý do khiến xe không cho thuê được đều nằm ở đây, **cùng một bảng**.

```sql
CREATE TABLE availability.reservation (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code            TEXT        NOT NULL,   -- định danh nghiệp vụ, dùng cho mọi chuyển trạng thái
    vehicle_id      BIGINT      NOT NULL,   -- ID logic sang schema vehicle, KHÔNG khoá ngoại
    period          TSTZRANGE   NOT NULL,   -- ĐÃ bao gồm khoảng đệm
    kind            TEXT        NOT NULL,
    status          TEXT        NOT NULL,
    booking_code    TEXT        NULL,       -- có giá trị khi kind = RENTAL; KHÔNG unique (gia hạn sinh nhiều bản ghi cho một đơn)
    reason          TEXT        NULL,       -- lý do khoá vận hành
    hold_expires_at TIMESTAMPTZ NULL,       -- bắt buộc khi status = HELD
    created_at      TIMESTAMPTZ NOT NULL,
    status_changed_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_reservation_code UNIQUE (code),

    CONSTRAINT chk_reservation_kind CHECK (kind IN (
        'RENTAL', 'MAINTENANCE', 'INSPECTION', 'TRANSFER', 'OWNER_BLOCK', 'COMPLIANCE_HOLD')),

    CONSTRAINT chk_reservation_status CHECK (status IN (
        'HELD', 'CONFIRMED', 'IN_USE', 'BLOCKED', 'RELEASED', 'COMPLETED')),

    -- Hình dạng khoảng: không rỗng, có cận dưới, cận dưới ĐÓNG và cận trên MỞ.
    -- `[)` phải ép ở đây, không chỉ trông vào SQL lúc ghi — nếu lọt `[]` thì
    -- mọi lượt thuê liền kề sẽ bị từ chối oan.
    CONSTRAINT chk_period_shape CHECK (
        NOT isempty(period)
        AND NOT lower_inf(period)
        AND lower_inc(period)
        AND NOT upper_inc(period)
    ),

    -- Chỉ COMPLIANCE_HOLD được phép không chặn trên (BR-015).
    -- Khoá vô hạn trên một đơn thuê là khoá xe vĩnh viễn.
    CONSTRAINT chk_unbounded_only_compliance CHECK (
        NOT upper_inf(period) OR kind = 'COMPLIANCE_HOLD'
    ),

    -- HELD phải có hạn, và hạn phải nằm sau lúc tạo.
    -- CSDL ép HÌNH DẠNG của bất biến; ĐỘ DÀI hạn là tham số cấu hình do ứng dụng giữ.
    CONSTRAINT chk_hold_has_ttl CHECK (
        status <> 'HELD'
        OR (hold_expires_at IS NOT NULL AND hold_expires_at > created_at)
    ),

    CONSTRAINT chk_rental_has_code CHECK (kind <> 'RENTAL' OR booking_code IS NOT NULL)
);

ALTER TABLE availability.reservation
  ADD CONSTRAINT reservation_no_overlap
  EXCLUDE USING gist (
      vehicle_id WITH =,
      period     WITH &&
  ) WHERE (status IN ('HELD', 'CONFIRMED', 'IN_USE', 'BLOCKED', 'COMPLETED'));

CREATE INDEX idx_reservation_vehicle_period
    ON availability.reservation USING gist (vehicle_id, period);
CREATE INDEX idx_reservation_hold_expiry
    ON availability.reservation (hold_expires_at) WHERE status = 'HELD';

-- Bổ sung ở V005 (V004 đã chạy nên không sửa lại).
ALTER TABLE availability.reservation
  -- Cặp kind/status hợp lệ theo status-flow §2: khoá vận hành không qua HELD,
  -- CONFIRMED, IN_USE; đơn thuê không bao giờ BLOCKED.
  ADD CONSTRAINT chk_kind_status CHECK (
      (kind = 'RENTAL' AND status IN ('HELD', 'CONFIRMED', 'IN_USE', 'RELEASED', 'COMPLETED'))
      OR (kind <> 'RENTAL' AND status IN ('BLOCKED', 'COMPLETED'))
  ),
  -- Khoá do giấy tờ luôn không chặn trên và luôn BLOCKED (BR-015).
  -- Cùng với chk_unbounded_only_compliance: COMPLIANCE_HOLD <=> không chặn trên.
  ADD CONSTRAINT chk_compliance_open_blocked CHECK (
      kind <> 'COMPLIANCE_HOLD' OR (upper_inf(period) AND status = 'BLOCKED')
  );
```

### Ba điều không được phá

**Cột `kind` là mấu chốt.** Nếu tách `maintenance_schedule` thành bảng riêng, ràng buộc **không nhìn
thấy** lịch bảo dưỡng, và CSDL sẽ vui vẻ cho khách đặt thuê đè lên ngày xe nằm gara. Một bảng,
một ràng buộc, mọi lý do bận đều bình đẳng.

**`period` đã cộng khoảng đệm.** 2 giờ cho gói ngày, 1 giờ cho gói giờ (BR-109, BR-116). Cộng ở tầng
application khi tạo bản ghi, **không phải** khi hiển thị cho khách.

**`HELD` bắt buộc có hạn** — 1 tiếng (BR-103), có job dọn. Không có hạn thì xe bị khoá vĩnh viễn
bởi đơn khách bỏ dở. Từ Task 9, job nằm ở `booking` và đi qua `availability.api`: mỗi khoá lịch hết hạn xử lý
trong transaction riêng, nhả chỗ và huỷ đơn cùng commit; một dòng lỗi không chặn các dòng khác. Ghi vào bảng
khoá lịch vẫn chỉ do `availability` (R7).

`CHECK` chỉ ép **hình dạng**: có hạn, và hạn nằm sau lúc tạo. **Độ dài một tiếng là tham số cấu
hình** (BR-225) do ứng dụng giữ, không viết vào `CHECK` — nhúng một con số nghiệp vụ vào DDL nghĩa
là đổi nó phải chạy migration, đi ngược ADR-0013.

Nguyên tắc chung: **CSDL ép hình dạng bất biến, ứng dụng giữ giá trị chính sách.**

### `COMPLETED` vẫn nằm trong ràng buộc loại trừ — có chủ đích

Đơn thuê tới 12:00 với đệm 2 giờ có khoảng khoá `[…, 14:00)`. Khách trả xe lúc 12:00 và bản ghi
chuyển sang `COMPLETED` — nhưng **khoảng đệm tới 14:00 vẫn phải chặn**, vì xe chưa được dọn và nạp
nhiên liệu.

Nếu loại `COMPLETED` khỏi mệnh đề `WHERE`, một lượt thuê lúc 12:30 sẽ lọt. Giữ nó lại thì chính
`period` lo phần còn lại: bản ghi đã hoàn tất trong quá khứ không chồng với lượt tương lai, nên
không chặn nhầm ai.

`RELEASED` thì ngược lại — chỗ giữ đã nhả thì không được chặn gì nữa.

**Hệ quả phải nhớ:** bản ghi **không chặn trên** mà sang `COMPLETED` thì chặn **mãi mãi**. Vì vậy
`COMPLIANCE_HOLD` không bao giờ được hoàn tất — `chk_compliance_open_blocked` ép điều đó. Task 5 đã
suýt để lọt lỗi này vì status-flow §2 từng vẽ khoá giấy tờ đi chung đường `BLOCKED → COMPLETED`.

Khoá vận hành hữu hạn (bảo dưỡng, điều chuyển…) sang `COMPLETED` thì vẫn chặn tới hết khoảng đã đặt,
kể cả khi xong sớm. Có nên nhả phần còn lại không — chưa chốt.

### Khoá do giấy tờ hết hạn — khoảng không chặn trên

`kind = 'COMPLIANCE_HOLD'` dùng cho trường hợp đăng kiểm hoặc TNDS hết hạn (BR-015).
Khoảng của nó **không có chặn trên**:

```sql
-- hết hạn ngày D, chặn mọi thứ từ D trở đi
INSERT INTO availability.reservation (vehicle_id, period, kind, status)
VALUES (:vehicle_id, tstzrange(:expires_at, NULL, '[)'), 'COMPLIANCE_HOLD', 'BLOCKED');
```

`tstzrange(x, NULL)` là khoảng vô hạn về phía trên, và ràng buộc loại trừ xử lý được nó bình thường —
mọi đơn thuê sau `D` đều bị từ chối.

Gia hạn giấy tờ thì **`UPDATE` điểm bắt đầu** tới hạn mới, không xoá rồi tạo lại. Xoá rồi tạo lại tạo
ra một khoảnh khắc xe không bị chặn, và dưới đồng thời thì khoảnh khắc đó đủ để lọt một đơn. Điểm bắt
đầu chỉ được dời **về sau** — thu hẹp khoảng thì không thể sinh chồng lịch mới.

Mỗi xe có tối đa **một** `COMPLIANCE_HOLD` — **không** phải một cho mỗi loại giấy tờ: hai khoảng không
chặn trên trên cùng một xe luôn chồng nhau, nên ràng buộc loại trừ từ chối cái thứ hai. Điểm bắt đầu là
hạn **sớm nhất** trong các giấy tờ bắt buộc; gia hạn một giấy tờ thì dời tới hạn sớm nhất mới.
(Bản trước của đoạn này ghi "một cho mỗi loại giấy tờ" — sai, ràng buộc không cho phép.)

Khoá phải được tạo **ngay khi biết ngày hết hạn** — lúc duyệt xe (BR-005) — không đợi tới ngày `D`.
Đợi thì một đơn đã đặt qua mốc `D` sẽ khiến CSDL từ chối tạo khoá, và BR-016 mất tác dụng.

### Câu ghi nào kích hoạt ràng buộc loại trừ — và vì sao phải bọc savepoint

Ràng buộc loại trừ được kiểm **sau khi** ghi mục index mới. Hai câu ghi chồng lịch chạy cùng lúc có thể
cùng thấy bản ghi chưa commit của nhau và chờ nhau: **deadlock** (`40P01`). Bất biến không thủng — chỉ
một bên commit — nhưng bên thua nhận lỗi 500 thay vì 409.

Câu ghi nào kích hoạt kiểm tra:

| Câu ghi | Kích hoạt? | Đã đo (Task 5) |
|---|---|---|
| `INSERT` vào vùng chặn | Có | 10 deadlock / 8.703 giao dịch, 2 luồng |
| `UPDATE` đổi `period` (dời điểm bắt đầu) | Có | — cùng cơ chế |
| `UPDATE` **chỉ đổi `status`**, trạng thái mới vẫn trong vùng chặn (xác nhận, bàn giao, hoàn tất) | **Có** | 7 deadlock / 56 lần đổi trạng thái khi có INSERT chồng chạy song song |
| `UPDATE` sang `RELEASED` | Không — bản ghi mới ra khỏi vùng chặn | — |

Dòng thứ ba không hiển nhiên: `status` nằm trong mệnh đề `WHERE` của index loại trừ, nên PostgreSQL
**không** dùng HOT update được (đo: 0/56 lần là HOT) — mỗi lần đổi trạng thái lại ghi mục index mới và
kiểm lại ràng buộc.

Cách xử lý (backend-guideline §3): **mọi câu ghi** vào bảng có ràng buộc loại trừ chạy trong savepoint
của transaction bên gọi, thử lại `40P01` tối đa 3 lần. Bọc cả câu sang `RELEASED` cho đồng nhất — ít một
ngoại lệ phải nhớ. Bỏ `ON CONFLICT` **không** giúp gì: đo ra tần suất deadlock tương đương.

### Cùng cơ chế cho người
```sql
ALTER TABLE dispatch.driver_assignment
  ADD CONSTRAINT driver_assignment_no_overlap
  EXCLUDE USING gist (driver_id WITH =, period WITH &&)
  WHERE (status IN ('ASSIGNED', 'IN_PROGRESS'));
```
Tương tự cho phân công nhân viên giao xe. Một người là tài nguyên vật lý không nhân bản được,
giống hệt chiếc xe.

---

## 5. PostGIS

```sql
ALTER TABLE branch.branch
  ADD COLUMN location geography(Point, 4326) NOT NULL;
CREATE INDEX idx_branch_location ON branch.branch USING gist (location);
```

```sql
SELECT b.id, ST_Distance(b.location, :origin) AS distance_m
FROM branch.branch b
WHERE ST_DWithin(b.location, :origin, :radius_m)
ORDER BY distance_m
```

`ST_DWithin` dùng được index không gian; công thức khoảng cách viết tay thì không, và sẽ quét toàn
bảng. Đừng tự viết lại.

### PostGIS ở schema `public`, và DDL phải ghi rõ schema

Extension cài vào schema **`public`** của `car_rental`. Nhưng ADR-0008 bắt mỗi module một schema
riêng — nên bảng ở schema `branch` dùng kiểu `geography` sẽ phải dựa vào `search_path` để tìm ra kiểu
đó ở `public`.

Chạy thì vẫn chạy, cho tới ngày ai đó siết `search_path` vì lý do bảo mật, và migration hỏng ở chỗ
rất khó đoán.

**Quy tắc:** mọi DDL và SQL nghiệp vụ **ghi rõ schema cho kiểu PostGIS**:

```sql
-- ĐÚNG
ALTER TABLE branch.branch ADD COLUMN location public.geography(Point, 4326) NOT NULL;

-- SAI — phụ thuộc search_path
ALTER TABLE branch.branch ADD COLUMN location geography(Point, 4326) NOT NULL;
```

Ngoài ra, `search_path` của database `car_rental` được **ghim tường minh** ở script khởi tạo, không
dựa vào mặc định của server.

**Vì sao không đặt PostGIS vào schema riêng (`extensions`).** Nghe sạch hơn, nhưng PostGIS ở schema
ngoài `public` là nguồn trục trặc đã biết: thứ tự khi `pg_dump`/`pg_restore`, và các công cụ mặc
định giả định `public`. Lợi ích thu được chỉ là một schema `public` gọn mắt — trong khi cái bảo vệ
thật sự là việc ghi rõ schema trong DDL, và việc đó không tốn gì.

---

## 6. Cấu hình có hiệu lực theo thời gian (ADR-0013)

```sql
CREATE TABLE config.business_parameter (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    param_key      TEXT        NOT NULL,
    value          JSONB       NOT NULL,
    effective_from TIMESTAMPTZ NOT NULL,
    changed_by     BIGINT      NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_param_lookup ON config.business_parameter (param_key, effective_from DESC);
```

**Không bao giờ `UPDATE` giá trị cũ** — luôn `INSERT` bản ghi mới với `effective_from` mới.
Mất lịch sử nghĩa là mất khả năng trả lời "lúc khách đặt đơn đó thì phí tài xế là bao nhiêu", và
đó chính là câu phải trả lời khi khiếu nại.

Danh sách ngày lễ là **bảng dữ liệu**, không phải hằng số trong code.

Module `config` chưa làm. Cho tới khi có, tham số và danh sách ngày lễ đọc từ cấu hình ứng dụng qua
port — đánh đổi và điều kiện ở ADR-0013, mục làm rõ 09/10/2026.

---

## 7. Bằng chứng bất biến (ADR-0015)

Bảng trong schema `handover` và `compliance`:
- **Không có thao tác `DELETE`.** Rule R8 quét SQL và chặn.
- Không `UPDATE` nội dung đã ký. Bổ sung thì thêm phiên bản mới.
- Ảnh và giấy tờ ở object storage; CSDL chỉ giữ khoá object.
- Ảnh bàn giao **giữ nguyên mốc thời gian và toạ độ** — đó là phần giá trị pháp lý.

Xoá tài khoản khách **không** xoá các bảng này (BR-123).

---

## 8. Ràng buộc bắt buộc khác

| Quy tắc | Cách ép |
|---|---|
| Một số điện thoại một tài khoản | `UNIQUE (phone_number)` trên `identity.account` |
| Một biển số một xe | `UNIQUE (plate_number)` trên `vehicle.vehicle` |
| `ownership_type` không đổi sau khi tạo | Trigger chặn `UPDATE` cột này |
| Xe PARTNER phải có chủ, xe COMPANY thì không | `CHECK ((ownership_type='PARTNER' AND host_id IS NOT NULL) OR (ownership_type='COMPANY' AND host_id IS NULL))` |
| Xe COMPANY phải thuộc chi nhánh | `CHECK (ownership_type <> 'COMPANY' OR branch_id IS NOT NULL)` |
| Một thao tác tiền chỉ chạy một lần | `UNIQUE (idempotency_key)` |
| Một đơn chỉ sinh một khoản chi trả | `UNIQUE (booking_code)` trên `settlement.payout` |
| Một khách đánh giá một đơn một lần | `UNIQUE (booking_code, reviewer_role)` |
| Số tiền không âm | `CHECK (amount >= 0)` |
| Hoa hồng không vượt tỷ lệ cọc | Kiểm ở application khi admin cấu hình (BR-207) |

## 9. Index thường dùng
`vehicle_id` · `branch_id` · `booking_code` · `customer_id` · `driver_id` · `status` ·
`ownership_type` · `rental_type` · `created_at` · `period` (GIST) · `location` (GIST) ·
`plate_number` · `phone_number` · `idempotency_key`.

## 10. Dữ liệu nhạy cảm
- Không lưu file nhị phân trong CSDL, chỉ lưu khoá object.
- Ảnh giấy tờ truy cập qua liên kết ký ngắn hạn, sinh mỗi lần, không cache.
- Số CCCD và GPLX: lưu bản hash để tìm kiếm, mã hoá bản rõ.
- Vị trí xe và tài xế là dữ liệu nhạy cảm — chỉ lộ khi đang có chuyến.
- Audit mọi lần đọc giấy tờ của người khác.
