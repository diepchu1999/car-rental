import { memo, type ReactNode } from "react";
import type { Booking } from "../api/customer-bookings";
import { bookingStatusLabel } from "../booking-status";
import { RentalSummary } from "./RentalSummary";
import { RentalPriceBreakdown } from "./RentalPriceBreakdown";
import "./BookingView.css";

export function BookingStatus({ status }: { status?: string }) {
  const tone =
    status === "PENDING_PAYMENT"
      ? "warn"
      : status === "CONFIRMED"
        ? "ok"
        : "neutral";
  return (
    <span className="rental-badge" data-tone={tone}>
      {bookingStatusLabel(status)}
    </span>
  );
}

export function BookingArrow() {
  return (
    <svg
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M4 12h15m-6-6 6 6-6 6" />
    </svg>
  );
}

// Đồng hồ cập nhật mỗi giây, vé và các dòng tiền chỉ đổi khi có dữ liệu đơn mới.
const BookingSummary = memo(RentalSummary);
const BookingPrices = memo(RentalPriceBreakdown);

/** Giữ nguyên các khoản tiền trên đơn (BR-201/202), kể cả khi đã huỷ. */
export function BookingContent({
  booking,
  children,
}: {
  booking: Booking;
  children?: ReactNode;
}) {
  return (
    <div className="rental-content">
      <div className="booking-trip">
        <BookingSummary rental={booking} showPhoto />
        {children}
      </div>
      <BookingPrices rental={booking} payment={booking} />
    </div>
  );
}
