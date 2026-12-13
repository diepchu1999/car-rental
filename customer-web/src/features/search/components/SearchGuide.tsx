import { SearchIcon } from "./SearchIcon";

export function SearchGuide() {
  return (
    <>
      <section className="search-guide" aria-labelledby="search-steps-title">
        <h2 id="search-steps-title">Đặt xe trong 3 bước</h2>
        <ol>
          <li>
            <span className="search-guide-icon">
              <SearchIcon name="search" size={23} />
            </span>
            <div>
              <h3>Tìm xe</h3>
              <p>Chọn điểm nhận, thời gian thuê rồi xem giá cho cả chuyến.</p>
            </div>
          </li>
          <li>
            <span className="search-guide-icon">
              <SearchIcon name="receipt" size={23} />
            </span>
            <div>
              <h3>Đặt xe và chuyển cọc</h3>
              <p>
                Kiểm tra báo giá và giấy tờ đã duyệt. Tạo đơn để xem thông tin
                chuyển khoản.
              </p>
            </div>
          </li>
          <li>
            <span className="search-guide-icon">
              <SearchIcon name="car" size={23} />
            </span>
            <div>
              <h3>Nhận xe tại chi nhánh</h3>
              <p>Đến địa chỉ trong đơn vào giờ nhận xe đã chọn.</p>
            </div>
          </li>
        </ol>
      </section>
      <section
        className="search-money-guide"
        aria-labelledby="search-money-title"
      >
        <h2 id="search-money-title">Ba khoản tiền khi thuê xe</h2>
        <dl>
          <div>
            <dt>Cọc</dt>
            <dd>
              Phần tiền thuê trả trước để giữ xe. Khi nhận xe, khoản này được
              trừ vào tiền thuê. Chỉ hoàn khi huỷ đơn đúng quy định.
            </dd>
          </div>
          <div>
            <dt>Phần còn lại</dt>
            <dd>Phần tiền thuê sau khi trừ cọc, trả khi nhận xe.</dd>
          </div>
          <div>
            <dt>Thế chấp</dt>
            <dd>
              Tiền mặt hoặc xe máy kèm cà vẹt để bảo đảm. Hoàn 100% ngay sau khi
              trả xe.
            </dd>
          </div>
        </dl>
      </section>
    </>
  );
}
