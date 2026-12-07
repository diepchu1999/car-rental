import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { Link, useParams } from "react-router";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { readBooking } from "../api/customer-bookings";
import { RentalPriceBreakdown, RentalSummary } from "./RentalSummary";

const statusLabels = {
  PENDING_PAYMENT: "Chờ trả cọc",
  CONFIRMED: "Đã xác nhận",
  CANCELLED: "Đã huỷ",
};

/** Đọc lại đơn bằng mã để hiển thị giá đã đóng băng và nơi nhận xe hiện tại. */
export function BookingDetailPage({
  api,
  onSignIn,
}: {
  api: WebServices["api"];
  onSignIn: () => void;
}) {
  const { code = "" } = useParams<{ code: string }>();
  const booking = useQuery({
    queryKey: ["customer", "booking", code],
    queryFn: ({ signal }) => readBooking(api, code, signal),
    retry: false,
  });
  return (
    <section className="customer-card mx-auto max-w-2xl space-y-5">
      <h1 className="customer-title">Chi tiết đơn thuê</h1>
      {booking.isError ? (
        <PrivateApiError
          error={booking.error}
          onSignIn={onSignIn}
          onRetry={() => void booking.refetch()}
        />
      ) : booking.data ? (
        <>
          <p className="font-semibold">
            {booking.data.code}
            {booking.data.status && ` · ${statusLabels[booking.data.status]}`}
          </p>
          <RentalSummary rental={booking.data} />
          <RentalPriceBreakdown rental={booking.data} payment={booking.data} />
        </>
      ) : (
        <p role="status">Đang tải đơn thuê…</p>
      )}
      <Link className="customer-button" to="/">
        Về trang tìm xe
      </Link>
    </section>
  );
}
