import { ApiClientError } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router";
import { useFormAction } from "../../../lib/use-form-action";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import {
  createBooking,
  createQuote,
  findPendingBooking,
} from "../api/customer-bookings";
import type { Quote } from "../api/customer-bookings";
import { repeatQuoteSelection, searchReturnPath } from "../quote-selection";
import { RentalPriceBreakdown, RentalSummary } from "./RentalSummary";

function useQuoteExpired(expiresAt: string | undefined) {
  const deadline = Date.parse(expiresAt ?? "");
  const [elapsed, setElapsed] = useState(false);
  useEffect(() => {
    if (!Number.isFinite(deadline) || deadline <= Date.now()) return;
    const timer = window.setTimeout(
      () => setElapsed(true),
      deadline - Date.now(),
    );
    return () => window.clearTimeout(timer);
  }, [deadline]);
  return elapsed || (Number.isFinite(deadline) && deadline <= Date.now());
}

export function QuoteOffer({
  api,
  code,
  quote,
  search,
  onSignIn,
}: {
  api: WebServices["api"];
  code: string;
  quote: Quote;
  search: string;
  onSignIn: () => void;
}) {
  const navigate = useNavigate();
  const booking = useFormAction();
  const renewal = useFormAction();
  const idempotencyKey = useRef<string | null>(null);
  const expired = useQuoteExpired(quote.expiresAt);
  const failure =
    booking.error instanceof ApiClientError ? booking.error.code : undefined;
  const pendingConflict = failure === "BOOKING_PENDING_PAYMENT_EXISTS";
  const pending = useQuery({
    queryKey: ["customer", "newest-booking", code],
    queryFn: ({ signal }) => findPendingBooking(api, signal),
    enabled: pendingConflict,
    retry: false,
  });
  const bookingBlocked =
    (pendingConflict && pending.data !== null) ||
    failure === "IDEMPOTENCY_KEY_REUSED" ||
    failure === "VEHICLE_NOT_AVAILABLE";
  // Sau lỗi mạng, server có thể đã tạo đơn. Cho phép gửi lại cùng key để nhận đơn đó.
  const needsNewQuote =
    failure === "QUOTE_EXPIRED" || (expired && idempotencyKey.current === null);
  const replacement = repeatQuoteSelection(quote);
  const searchPath = searchReturnPath(search);
  const needsDocuments =
    failure === "IDENTITY_CARD_NOT_VERIFIED" ||
    failure === "DRIVER_LICENSE_NOT_VERIFIED";

  function book() {
    void booking.run(async (signal) => {
      const key = (idempotencyKey.current ??= crypto.randomUUID());
      const bookingCode = await createBooking(api, code, key, signal);
      signal.throwIfAborted();
      void navigate(`/don-cua-toi/${encodeURIComponent(bookingCode)}`, {
        replace: true,
      });
    });
  }

  function renew() {
    if (!replacement) return;
    void renewal.run(async (signal) => {
      const newCode = await createQuote(api, replacement, signal);
      signal.throwIfAborted();
      void navigate(`/bao-gia/${encodeURIComponent(newCode)}${search}`, {
        replace: true,
      });
    });
  }

  return (
    <>
      <RentalSummary rental={quote} />
      <RentalPriceBreakdown rental={quote} />
      <p className="text-sm text-muted">Số tiền cọc hiện sau khi tạo đơn.</p>
      {booking.error !== null && (
        <PrivateApiError error={booking.error} onSignIn={onSignIn} />
      )}
      {renewal.error !== null && (
        <PrivateApiError error={renewal.error} onSignIn={onSignIn} />
      )}
      {needsNewQuote && failure !== "QUOTE_EXPIRED" && (
        <p className="font-semibold" role="status">
          Báo giá đã hết hạn.
        </p>
      )}
      {pendingConflict && pending.isFetching && (
        <p role="status">Đang tìm đơn chờ trả cọc…</p>
      )}
      {pendingConflict && pending.isError && (
        <PrivateApiError
          error={pending.error}
          onSignIn={onSignIn}
          onRetry={() => void pending.refetch()}
        />
      )}
      {pendingConflict && pending.data === null && (
        <p role="status">Không tìm thấy đơn đang chờ trả cọc.</p>
      )}
      <div className="flex flex-wrap gap-3">
        {pendingConflict &&
          pending.data &&
          !pending.isFetching &&
          !pending.isError && (
            <Link
              className="customer-button customer-button-primary"
              to={`/don-cua-toi/${encodeURIComponent(pending.data)}`}
            >
              Mở đơn đang chờ trả cọc
            </Link>
          )}
        {needsDocuments && (
          <Link className="customer-button" to="/giay-to">
            Về Giấy tờ
          </Link>
        )}
        {needsNewQuote && replacement && (
          <button
            type="button"
            className="customer-button customer-button-primary"
            disabled={renewal.working}
            onClick={renew}
          >
            {renewal.working ? "Đang tạo báo giá…" : "Tạo báo giá mới"}
          </button>
        )}
        {!needsNewQuote && !bookingBlocked && (
          <button
            type="button"
            className="customer-button customer-button-primary"
            disabled={booking.working}
            onClick={book}
          >
            {booking.working
              ? "Đang đặt xe…"
              : pendingConflict
                ? "Thử đặt xe lại"
                : "Đặt xe"}
          </button>
        )}
        <Link className="customer-button" to={searchPath}>
          {failure === "VEHICLE_NOT_AVAILABLE"
            ? "Tìm xe khác cùng khung giờ"
            : "Về trang tìm xe"}
        </Link>
      </div>
    </>
  );
}
