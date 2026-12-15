import type { WebServices } from "@car-rental/web-shared";
import { useInfiniteQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { bookingListKey, listBookings } from "../api/customer-bookings";
import type { BookingListItem } from "../api/customer-bookings";
import { VehiclePhoto } from "../../../shared/components/VehiclePhoto";
import { BookingArrow, BookingStatus } from "./BookingView";
import { RentalLoading } from "./RentalLayout";
import { formatMoney, RentalItinerary } from "./RentalSummary";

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
    <section className="rental-page">
      <h1 className="ui-title">Đơn của tôi</h1>
      {bookings.isPending && (
        <RentalLoading message="Đang tải danh sách đơn…" />
      )}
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
        <div className="ui-card grid justify-items-start gap-4 text-muted">
          <svg
            aria-hidden="true"
            width="42"
            height="42"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M5 2h14v20l-3.5-2-3.5 2-3.5-2L5 22zM9 7h6m-6 4h6m-6 4h3" />
          </svg>
          <p>Bạn chưa có đơn thuê.</p>
          <Link to="/" className="ui-button ui-button-primary">
            Tìm xe <BookingArrow />
          </Link>
        </div>
      )}
      {items.length > 0 && (
        <ul className="booking-history">
          {items.map((booking, index) => (
            <BookingCard key={booking.code ?? index} booking={booking} />
          ))}
        </ul>
      )}
      {bookings.hasNextPage && !bookings.isFetchNextPageError && (
        <button
          type="button"
          className="ui-button justify-self-center"
          disabled={bookings.isFetching}
          onClick={() => void bookings.fetchNextPage()}
        >
          {bookings.isFetchingNextPage ? "Đang tải thêm…" : "Xem thêm đơn"}
        </button>
      )}
    </section>
  );
}

function BookingCard({ booking }: { booking: BookingListItem }) {
  const { vehicle, vehicleCode, code } = booking;
  const name =
    [vehicle?.make, vehicle?.model].filter(Boolean).join(" ") ||
    vehicle?.code ||
    vehicleCode ||
    "Xe thuê";
  return (
    <li className="booking-card">
      <div className="booking-card-heading">
        <div className="booking-thumbnail">
          <VehiclePhoto alt={name} />
        </div>
        <div className="min-w-0 wrap-anywhere">
          <p className="text-sm font-medium text-muted tabular-nums">
            {code ?? "Đơn thuê"}
          </p>
          <h2>{name}</h2>
          {!vehicle && (
            <p className="text-sm text-muted">
              Không còn tra được thông tin xe.
            </p>
          )}
        </div>
        <BookingStatus status={booking.status} />
      </div>
      <RentalItinerary rental={booking} />
      <div className="booking-card-footer">
        <p>
          Tổng cộng <strong>{formatMoney(booking.totalAmount)}</strong>
        </p>
        {code && (
          <Link
            to={`/don-cua-toi/${encodeURIComponent(code)}`}
            className="ui-button"
            aria-label={`Xem đơn ${code}`}
          >
            Xem đơn <BookingArrow />
          </Link>
        )}
      </div>
    </li>
  );
}
