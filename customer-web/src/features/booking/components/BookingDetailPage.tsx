import { ApiClientError } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { useFormAction } from "../../../lib/use-form-action";
import { NoticeNotification } from "../../../shared/components/Notification";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import {
  bookingDetailKey,
  bookingListKey,
  cancelBooking,
  declareBookingDeposit,
  readBooking,
} from "../api/customer-bookings";
import type { Booking } from "../api/customer-bookings";
import { bookingStatusLabel, depositWasDeclared } from "../booking-status";
import { PendingBookingPanel } from "./PendingBookingPanel";
import { RentalPriceBreakdown } from "./RentalPriceBreakdown";
import { RentalSummary } from "./RentalSummary";

type PageProps = { api: WebServices["api"]; onSignIn: () => void };

function shouldReadAfterWriteError(error: unknown) {
  return (
    error instanceof ApiClientError &&
    (error.code === "INTERNAL_ERROR" ||
      error.code === "HOLD_EXPIRED" ||
      error.code === "BOOKING_NOT_FOUND" ||
      error.code === "DEPOSIT_ALREADY_DECLARED" ||
      error.code === "BOOKING_INVALID_STATUS_TRANSITION" ||
      (error.status !== undefined && error.status >= 500))
  );
}

function BookingByCode({ api, code, onSignIn }: PageProps & { code: string }) {
  const queryClient = useQueryClient();
  const queryKey = bookingDetailKey(code);
  const action = useFormAction();
  const [success, setSuccess] = useState<string | null>(null);
  const booking = useQuery({
    queryKey,
    queryFn: ({ signal }) => readBooking(api, code, signal),
    retry: false,
  });
  const requiresBankAccount =
    action.error instanceof ApiClientError &&
    action.error.code === "BANK_ACCOUNT_REQUIRED";

  function update(kind: "declare" | "cancel") {
    void action.run(async (signal) => {
      setSuccess(null);
      const successMessage =
        kind === "declare" ? "Đã báo chuyển cọc." : "Đã huỷ đơn.";
      const send = kind === "declare" ? declareBookingDeposit : cancelBooking;
      let updated: Booking;
      try {
        updated = await send(api, code, signal);
      } catch (error) {
        // Thao tác có thể đã commit. Đọc trạng thái trước khi cho phép gửi lại.
        signal.throwIfAborted();
        if (!shouldReadAfterWriteError(error)) throw error;
        const current = await booking.refetch();
        signal.throwIfAborted();
        const applied =
          current.isSuccess &&
          (kind === "cancel"
            ? current.data.status === "CANCELLED"
            : depositWasDeclared(current.data) ||
              current.data.status === "CONFIRMED");
        if (current.isSuccess) {
          void queryClient.invalidateQueries({ queryKey: bookingListKey });
        }
        if (!applied) throw error;
        setSuccess(
          current.data.status === "CONFIRMED"
            ? "Tiền cọc đã được xác nhận."
            : successMessage,
        );
        return;
      }
      await queryClient.cancelQueries({ queryKey, exact: true });
      signal.throwIfAborted();
      queryClient.setQueryData(queryKey, updated);
      void queryClient.invalidateQueries({ queryKey: bookingListKey });
      setSuccess(successMessage);
    });
  }

  return (
    <section className="ui-card mx-auto max-w-2xl space-y-5">
      <h1 className="ui-title">Chi tiết đơn thuê</h1>
      {success && <NoticeNotification message={success} tone="success" />}
      {booking.isError ? (
        <PrivateApiError
          error={booking.error}
          onSignIn={onSignIn}
          onRetry={() => void booking.refetch()}
        />
      ) : booking.data ? (
        <>
          <p className="font-semibold">
            {booking.data.code ?? code} ·{" "}
            {bookingStatusLabel(booking.data.status)}
          </p>
          <RentalSummary rental={booking.data} />
          <RentalPriceBreakdown rental={booking.data} payment={booking.data} />
          {action.error !== null && (
            <PrivateApiError error={action.error} onSignIn={onSignIn}>
              {requiresBankAccount && (
                <Link to="/tai-khoan-ngan-hang" className="ui-button">
                  Đăng ký tài khoản ngân hàng
                </Link>
              )}
            </PrivateApiError>
          )}
          {booking.data.status === "PENDING_PAYMENT" && (
            <PendingBookingPanel
              booking={booking.data}
              reading={booking.isFetching}
              working={action.working}
              error={action.error}
              onDeclare={() => update("declare")}
              onCancel={() => update("cancel")}
              onRefresh={() => void booking.refetch()}
            />
          )}
        </>
      ) : (
        <p role="status">Đang tải đơn thuê…</p>
      )}
      <Link className="ui-button" to="/don-cua-toi">
        Về Đơn của tôi
      </Link>
    </section>
  );
}

/** Đọc đơn theo mã, tách trạng thái thao tác khi chuyển sang mã khác. */
export function BookingDetailPage(props: PageProps) {
  const { code = "" } = useParams<{ code: string }>();
  return <BookingByCode key={code} code={code} {...props} />;
}
