import { useId } from "react";
import type { ReactNode } from "react";
import type { Booking, Quote } from "../api/customer-bookings";
import { formatDateTime, formatMoney } from "./RentalSummary";
import "./RentalPriceBreakdown.css";

const priceLabels = new Map([
  ["DAY_BLOCK", "Tiền thuê theo ngày"],
  ["REMAINDER_HOURS", "Giờ lẻ sau gói ngày"],
  ["HOURLY_PACKAGE", "Gói thuê theo giờ"],
  ["OVERAGE_HOURS", "Giờ thuê vượt gói"],
]);
const dayLabels = new Map([
  ["WEEKDAY", "Ngày thường"],
  ["WEEKEND", "Cuối tuần"],
  ["HOLIDAY", "Ngày lễ"],
]);
const upliftFormatter = new Intl.NumberFormat("vi-VN", {
  style: "percent",
  maximumSignificantDigits: 6,
  signDisplay: "always",
});

/** Trình bày các khoản server trả về (BR-216), gồm bảo hiểm riêng (BR-231). */
export function RentalPriceBreakdown({
  rental,
  payment,
  children,
}: {
  rental: Quote | Booking;
  payment?: Pick<Booking, "deposit" | "balance">;
  children?: ReactNode;
}) {
  const titleId = useId();

  return (
    <section className="rental-receipt" aria-labelledby={titleId}>
      <h2 id={titleId}>Chi tiết giá</h2>
      <dl className="rental-price-list">
        {rental.lines?.map((line, index) => {
          const label = priceLabels.get(line.type ?? "") ?? "Tiền thuê";
          const day = dayLabels.get(line.dayType ?? "");
          const { uplift } = line;
          const displayUplift =
            day &&
            typeof uplift === "number" &&
            Number.isFinite(uplift) &&
            uplift > 0;
          return (
            <div
              key={index}
              className="rental-price-row rental-price-row--line"
            >
              <dt>
                {label}
                {line.hours !== undefined && ` · ${line.hours} giờ`}
                {(line.startAt || day) && (
                  <span className="rental-price-line-details">
                    {line.startAt && (
                      <span>{formatDateTime(line.startAt)}</span>
                    )}
                    {day && <span>{day}</span>}
                    {displayUplift && (
                      <span className="rental-price-uplift">
                        {upliftFormatter.format(uplift)}
                      </span>
                    )}
                  </span>
                )}
              </dt>
              <dd>{formatMoney(line.amount)}</dd>
            </div>
          );
        })}
        <div className="rental-price-row rental-price-row--subtotal">
          <dt>Tiền thuê</dt>
          <dd>{formatMoney(rental.rentalAmount)}</dd>
        </div>
        <div className="rental-price-row">
          <dt>Phí bảo hiểm</dt>
          <dd>{formatMoney(rental.insuranceFee)}</dd>
        </div>
        <div className="rental-price-row rental-price-row--total">
          <dt>Tổng cộng</dt>
          <dd>{formatMoney(rental.totalAmount)}</dd>
        </div>
      </dl>
      {payment && (
        <dl className="rental-payment-split">
          <div className="rental-price-row">
            <dt>Cọc</dt>
            <dd>{formatMoney(payment.deposit)}</dd>
          </div>
          <div className="rental-price-row">
            <dt>Phần còn lại</dt>
            <dd>{formatMoney(payment.balance)}</dd>
          </div>
        </dl>
      )}
      {children}
    </section>
  );
}
