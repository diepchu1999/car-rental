import type { Booking, BookingListItem, Quote } from "../api/customer-bookings";

const money = new Intl.NumberFormat("vi-VN", {
  style: "currency",
  currency: "VND",
});
const dateTime = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});
const priceLabels: Record<string, string | undefined> = {
  DAY_BLOCK: "Tiền thuê theo ngày",
  REMAINDER_HOURS: "Giờ lẻ sau gói ngày",
  HOURLY_PACKAGE: "Gói thuê theo giờ",
  OVERAGE_HOURS: "Giờ thuê vượt gói",
};
const dayLabels: Record<string, string | undefined> = {
  WEEKDAY: "Ngày thường",
  WEEKEND: "Cuối tuần",
  HOLIDAY: "Ngày lễ",
};

export function formatMoney(amount: number | undefined) {
  return amount === undefined ? "Chưa có thông tin" : money.format(amount);
}

export function formatDateTime(value: string | undefined) {
  const timestamp = Date.parse(value ?? "");
  return Number.isFinite(timestamp)
    ? dateTime.format(timestamp)
    : "Chưa có thông tin";
}

/** Dùng thông tin hiển thị hiện tại và mã nghiệp vụ server trả về (BR-808). */
export function RentalSummary({ rental }: { rental: Quote | BookingListItem }) {
  const { vehicle, vehicleCode, branch, startAt, endAt } = rental;
  const branchCode = "branchCode" in rental ? rental.branchCode : undefined;
  return (
    <dl className="grid gap-4 rounded-lg bg-soft p-4 wrap-anywhere sm:grid-cols-2">
      <div>
        <dt className="text-sm text-muted">Xe thuê</dt>
        {vehicle ? (
          <dd className="font-semibold">
            {[vehicle.make, vehicle.model].filter(Boolean).join(" ") ||
              vehicle.code}
          </dd>
        ) : (
          <dd>
            {vehicleCode && <strong>{vehicleCode} · </strong>}
            Không còn tra được thông tin xe.
          </dd>
        )}
      </div>
      <div>
        <dt className="text-sm text-muted">Chi nhánh nhận xe</dt>
        {branch ? (
          <dd>
            <strong>{branch.name}</strong>
            <p>{branch.address}</p>
          </dd>
        ) : (
          <dd>
            {branchCode && <strong>{branchCode} · </strong>}
            Không còn tra được thông tin chi nhánh.
          </dd>
        )}
      </div>
      <div>
        <dt className="text-sm text-muted">Nhận xe (giờ Việt Nam)</dt>
        <dd>{formatDateTime(startAt)}</dd>
      </div>
      <div>
        <dt className="text-sm text-muted">Trả xe (giờ Việt Nam)</dt>
        <dd>{formatDateTime(endAt)}</dd>
      </div>
    </dl>
  );
}

/** Hiển thị các khoản tiền server trả về, gồm bảo hiểm tách riêng (BR-231). */
export function RentalPriceBreakdown({
  rental,
  payment,
}: {
  rental: Quote | Booking;
  payment?: Pick<Booking, "deposit" | "balance">;
}) {
  return (
    <div className="space-y-3">
      <h2 className="text-lg font-bold">Chi tiết giá</h2>
      <dl className="divide-y divide-line">
        {rental.lines?.map((line, index) => (
          <div
            key={index}
            className="flex flex-wrap justify-between gap-x-3 py-2"
          >
            <dt>
              {line.type
                ? (priceLabels[line.type] ?? "Tiền thuê")
                : "Tiền thuê"}
              {line.dayType &&
                dayLabels[line.dayType] &&
                ` · ${dayLabels[line.dayType]}`}
              {line.hours !== undefined && ` · ${line.hours} giờ`}
              {line.startAt && (
                <span className="block text-sm text-muted">
                  {formatDateTime(line.startAt)}
                </span>
              )}
            </dt>
            <dd className="font-semibold">{formatMoney(line.amount)}</dd>
          </div>
        ))}
        <PriceRow label="Tiền thuê" amount={rental.rentalAmount} />
        <PriceRow label="Phí bảo hiểm" amount={rental.insuranceFee} />
        <PriceRow label="Tổng cộng" amount={rental.totalAmount} emphasized />
        {payment && (
          <>
            <PriceRow label="Cọc" amount={payment.deposit} />
            <PriceRow label="Phần còn lại" amount={payment.balance} />
          </>
        )}
      </dl>
    </div>
  );
}

function PriceRow({
  label,
  amount,
  emphasized = false,
}: {
  label: string;
  amount: number | undefined;
  emphasized?: boolean;
}) {
  return (
    <div
      className={`flex flex-wrap justify-between gap-x-3 py-2 ${emphasized ? "text-lg font-bold" : ""}`}
    >
      <dt>{label}</dt>
      <dd className="font-semibold">{formatMoney(amount)}</dd>
    </div>
  );
}
