import type { Booking } from "./api/customer-bookings";

const statusLabels = new Map([
  ["PENDING_PAYMENT", "Chờ trả cọc"],
  ["CONFIRMED", "Đã xác nhận"],
  ["CANCELLED", "Đã huỷ"],
]);

/** Hiển thị được trạng thái mới do backend bổ sung trước khi frontend cập nhật. */
export function bookingStatusLabel(status: string | undefined) {
  return (status && statusLabels.get(status)) || "Chưa rõ trạng thái";
}

export function depositWasDeclared(booking: Booking) {
  return (
    booking.depositStatus === "DECLARED" || Boolean(booking.depositDeclaredAt)
  );
}
