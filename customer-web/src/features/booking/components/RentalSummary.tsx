import { VehiclePhoto } from "../../../shared/components/VehiclePhoto";
import type { BookingListItem, Quote } from "../api/customer-bookings";
import "./RentalSummary.css";

const money = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 0 });
const dateTime = new Intl.DateTimeFormat("en-US", {
  weekday: "short",
  day: "2-digit",
  month: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
  timeZone: "Asia/Ho_Chi_Minh",
});
const weekdays: Readonly<Record<string, string>> = {
  Sun: "CN",
  Mon: "T2",
  Tue: "T3",
  Wed: "T4",
  Thu: "T5",
  Fri: "T6",
  Sat: "T7",
};
const missingInformation = "Chưa có thông tin";

function vietnamDateAndTime(value: string | undefined) {
  const timestamp = Date.parse(value ?? "");
  if (!Number.isFinite(timestamp)) return null;
  const parts = Object.fromEntries(
    dateTime.formatToParts(timestamp).map(({ type, value }) => [type, value]),
  );
  return {
    date: `${weekdays[parts.weekday ?? ""]} ${parts.day}/${parts.month}`,
    time: `${parts.hour}:${parts.minute}`,
  };
}

export function formatMoney(amount: number | undefined) {
  return amount === undefined ? missingInformation : `${money.format(amount)}đ`;
}

export function formatDateTime(value: string | undefined) {
  const parts = vietnamDateAndTime(value);
  return parts ? `${parts.date} · ${parts.time}` : missingInformation;
}

/** Dùng thông tin hiển thị hiện tại và mã nghiệp vụ server trả về (BR-808). */
export function RentalSummary({
  rental,
  showPhoto = false,
}: {
  rental: Quote | BookingListItem;
  showPhoto?: boolean;
}) {
  const { vehicle, vehicleCode } = rental;
  const vehicleName = [vehicle?.make, vehicle?.model].filter(Boolean).join(" ");
  const displayedVehicleCode = vehicle?.code ?? vehicleCode;

  return (
    <div className="rental-summary">
      <div className="rental-summary-identity">
        {showPhoto ? (
          <div className="w-24 shrink-0">
            <VehiclePhoto
              alt={vehicleName || displayedVehicleCode || "Xe thuê"}
            />
          </div>
        ) : (
          <span aria-hidden="true" className="rental-summary-icon">
            <svg
              width="32"
              height="32"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="m3 13 2-5 1-2h12l1 2 2 5v6h-3v-2H6v2H3zm1-1h16m-14 2h2m8 0h2" />
            </svg>
          </span>
        )}
        <dl className="rental-summary-field">
          <dt>Xe thuê</dt>
          {vehicle ? (
            <dd>
              <strong className="rental-summary-name">
                {vehicleName || displayedVehicleCode || missingInformation}
              </strong>
              {vehicleName && displayedVehicleCode && (
                <span className="rental-summary-code">
                  {displayedVehicleCode}
                </span>
              )}
            </dd>
          ) : (
            <dd>
              {vehicleCode && <strong>{vehicleCode} · </strong>}
              Không còn tra được thông tin xe.
            </dd>
          )}
        </dl>
      </div>
      <RentalItinerary rental={rental} />
    </div>
  );
}

/** Vé giờ và địa chỉ chi nhánh dùng chung cho thẻ lịch sử và màn chi tiết. */
export function RentalItinerary({
  rental,
}: {
  rental: Quote | BookingListItem;
}) {
  const { branch, startAt, endAt } = rental;
  const branchCode = "branchCode" in rental ? rental.branchCode : undefined;
  return (
    <>
      <div>
        <p className="rental-ticket-zone">Lịch thuê · giờ Việt Nam</p>
        <div className="rental-ticket-shadow">
          <dl
            className="rental-ticket"
            aria-label="Lịch thuê theo giờ Việt Nam"
          >
            <RentalTicketTime label="Nhận xe" value={startAt} />
            <RentalTicketTime label="Trả xe" value={endAt} />
          </dl>
        </div>
      </div>
      <div className="rental-summary-identity rental-summary-branch">
        <svg
          aria-hidden="true"
          width="21"
          height="21"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0Zm-5 0a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z" />
        </svg>
        <dl className="rental-summary-field">
          <dt>Chi nhánh nhận xe</dt>
          {branch ? (
            <dd>
              <strong>{branch.name}</strong>
              <span className="rental-summary-address">{branch.address}</span>
            </dd>
          ) : (
            <dd>
              {branchCode && <strong>{branchCode} · </strong>}
              Không còn tra được thông tin chi nhánh.
            </dd>
          )}
        </dl>
      </div>
    </>
  );
}

function RentalTicketTime({
  label,
  value,
}: {
  label: string;
  value: string | undefined;
}) {
  const parts = vietnamDateAndTime(value);
  return (
    <div className="rental-ticket-time">
      <dt>{label}</dt>
      <dd>
        {parts ? (
          <time dateTime={value}>
            <strong>{parts.time}</strong>
            <span>{parts.date}</span>
          </time>
        ) : (
          <span>{missingInformation}</span>
        )}
      </dd>
    </div>
  );
}
