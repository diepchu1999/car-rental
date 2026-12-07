import type { WebServices } from "@car-rental/web-shared";
import { useInfiniteQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { bookingListKey, listBookings } from "../api/customer-bookings";
import { bookingStatusLabel } from "../booking-status";
import { formatMoney, RentalSummary } from "./RentalSummary";

/** Hiển thị lịch sử đơn riêng của khách theo thứ tự và cursor từ server. */
export function BookingListPage({
  api,
  onSignIn,
}: {
  api: WebServices["api"];
  onSignIn: () => void;
}) {
  const bookings = useInfiniteQuery({
    queryKey: bookingListKey,
    initialPageParam: undefined as string | undefined,
    queryFn: ({ pageParam, signal }) =>
      listBookings(api, { cursor: pageParam }, signal),
    getNextPageParam: (lastPage) =>
      lastPage.hasMore ? (lastPage.nextCursor ?? undefined) : undefined,
    retry: false,
  });
  const items = bookings.data?.pages.flatMap((page) => page.items) ?? [];

  return (
    <section className="mx-auto grid max-w-3xl gap-5">
      <h1 className="customer-title">Đơn của tôi</h1>
      {bookings.isPending && <p role="status">Đang tải danh sách đơn…</p>}
      {bookings.isError && (
        <PrivateApiError
          error={bookings.error}
          onSignIn={onSignIn}
          onRetry={() =>
            void (bookings.isFetchNextPageError
              ? bookings.fetchNextPage()
              : bookings.refetch())
          }
        />
      )}
      {bookings.data && items.length === 0 && (
        <div className="customer-card space-y-4">
          <p>Bạn chưa có đơn thuê.</p>
          <Link to="/" className="customer-button customer-button-primary">
            Tìm xe
          </Link>
        </div>
      )}
      {items.length > 0 && (
        <ul className="grid gap-4">
          {items.map((booking, index) => (
            <li
              key={booking.code ?? index}
              className="customer-card grid min-w-0 gap-4 sm:p-6"
            >
              <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-2 wrap-anywhere">
                <h2 className="font-bold">{booking.code ?? "Đơn thuê"}</h2>
                <p className="text-sm font-semibold text-accent-strong">
                  {bookingStatusLabel(booking.status)}
                </p>
              </div>
              <RentalSummary rental={booking} />
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p>
                  Tổng cộng <strong>{formatMoney(booking.totalAmount)}</strong>
                </p>
                {booking.code && (
                  <Link
                    to={`/don-cua-toi/${encodeURIComponent(booking.code)}`}
                    className="customer-button"
                    aria-label={`Xem đơn ${booking.code}`}
                  >
                    Xem đơn
                  </Link>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
      {bookings.hasNextPage && !bookings.isFetchNextPageError && (
        <button
          type="button"
          className="customer-button justify-self-center"
          disabled={bookings.isFetching}
          onClick={() => void bookings.fetchNextPage()}
        >
          {bookings.isFetchingNextPage ? "Đang tải thêm…" : "Xem thêm đơn"}
        </button>
      )}
    </section>
  );
}
