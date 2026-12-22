import { ApiClientError } from "@car-rental/web-shared";
import * as Dialog from "@radix-ui/react-dialog";
import { useEffect, useRef, useState } from "react";
import type { Booking } from "../api/customer-bookings";
import { depositWasDeclared } from "../booking-status";
import { BookingArrow, BookingContent } from "./BookingView";
import { DepositTransferDetails } from "./DepositTransferDetails";
import { formatDateTime } from "./RentalSummary";

function useHoldCountdown(deadline: number) {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    if (!Number.isFinite(deadline)) return;
    let timer: number;
    function tick() {
      const current = Date.now();
      setNow(current);
      if (current < deadline) {
        timer = window.setTimeout(tick, Math.min(1000, deadline - current));
      }
    }
    tick();
    return () => window.clearTimeout(timer);
  }, [deadline]);
  return Number.isFinite(deadline)
    ? Math.max(0, Math.ceil((deadline - now) / 1000))
    : null;
}

function formatCountdown(totalSeconds: number) {
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor(totalSeconds / 60) % 60;
  const seconds = totalSeconds % 60;
  return [hours, minutes, seconds]
    .map((unit) => String(unit).padStart(2, "0"))
    .join(":");
}

/** Đồng hồ dùng hạn server. Chỉ đọc lại một lần khi mỗi hạn về 0. */
export function PendingBookingPanel({
  booking,
  reading,
  working,
  error,
  onDeclare,
  onCancel,
  onRefresh,
}: {
  booking: Booking;
  reading: boolean;
  working: boolean;
  error: unknown;
  onDeclare: () => void;
  onCancel: () => void;
  onRefresh: () => void;
}) {
  const deadline = Date.parse(booking.holdExpiresAt ?? "");
  const remaining = useHoldCountdown(deadline);
  const refreshedDeadline = useRef<number | null>(null);
  const declared = depositWasDeclared(booking);
  const failure = error instanceof ApiClientError ? error.code : undefined;
  const expired = remaining === 0 || failure === "HOLD_EXPIRED";
  const transfer =
    remaining !== null && !expired ? booking.depositTransfer : null;
  const disabled = working || reading;

  useEffect(() => {
    if (remaining !== 0 || disabled || refreshedDeadline.current === deadline)
      return;
    refreshedDeadline.current = deadline;
    onRefresh();
  }, [remaining, disabled, deadline, onRefresh]);

  return (
    <>
      <section className="booking-hold" aria-labelledby="hold-heading">
        <span className="booking-clock">
          <svg
            aria-hidden="true"
            width="24"
            height="24"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0zm-9-5v5l3 2" />
          </svg>
        </span>
        <div>
          <h2 id="hold-heading">Thời gian giữ chỗ còn lại</h2>
          <p className="text-sm text-muted">
            {remaining === null ? (
              "Chưa có thông tin về hạn giữ chỗ."
            ) : (
              <>
                Hạn giữ chỗ lúc {formatDateTime(booking.holdExpiresAt)} (giờ
                Việt Nam)
              </>
            )}
          </p>
        </div>
        {remaining !== null && (
          <span role="timer" aria-labelledby="hold-heading">
            {formatCountdown(expired ? 0 : remaining)}
          </span>
        )}
      </section>
      <BookingContent booking={booking}>
        <div className="booking-transfer">
          {expired ? (
            <p className="booking-info bg-warn-bg text-warn-ink" role="status">
              Hạn giữ chỗ đã qua. Vui lòng chờ trạng thái đơn được cập nhật.
            </p>
          ) : (
            <>
              {declared && (
                <p className="booking-info bg-ok-bg text-ok-ink">
                  Đang chờ kế toán đối chiếu.
                </p>
              )}
              {transfer && <DepositTransferDetails transfer={transfer} />}
              {booking.depositTransfer === null && (
                <p className="booking-info bg-warn-bg text-warn-ink">
                  Đơn này chưa có thông tin chuyển khoản cọc.
                </p>
              )}
            </>
          )}
          <div className="booking-actions">
            {expired && (
              <button
                type="button"
                className="ui-button ui-button-primary"
                disabled={disabled}
                onClick={onRefresh}
              >
                {reading ? "Đang cập nhật…" : "Cập nhật trạng thái"}
              </button>
            )}
            {transfer && !declared && booking.depositStatus === "PENDING" && (
              <button
                type="button"
                className="ui-button ui-button-primary"
                disabled={disabled}
                onClick={onDeclare}
              >
                Tôi đã chuyển khoản <BookingArrow />
              </button>
            )}
            <CancelBookingDialog
              code={booking.code}
              disabled={disabled}
              onCancel={onCancel}
            />
          </div>
          {working && <p role="status">Đang cập nhật đơn thuê…</p>}
        </div>
      </BookingContent>
    </>
  );
}

function CancelBookingDialog({
  code,
  disabled,
  onCancel,
}: {
  code?: string;
  disabled: boolean;
  onCancel: () => void;
}) {
  const keep = useRef<HTMLButtonElement>(null);
  return (
    <Dialog.Root>
      <Dialog.Trigger asChild>
        <button
          type="button"
          className="ui-button ui-button-danger"
          disabled={disabled}
        >
          Huỷ đơn
        </button>
      </Dialog.Trigger>
      <Dialog.Portal>
        <Dialog.Overlay className="ui-dialog-overlay z-70" />
        <Dialog.Content
          className="ui-dialog booking-cancel-dialog fixed top-1/2 left-1/2 z-80 max-h-[90dvh] w-[calc(100%-2rem)] max-w-md -translate-1/2 overflow-y-auto"
          onOpenAutoFocus={(event) => {
            event.preventDefault();
            keep.current?.focus();
          }}
        >
          <Dialog.Title>Huỷ đơn {code}?</Dialog.Title>
          <Dialog.Description className="text-muted">
            Chỗ giữ xe của đơn sẽ được giải phóng.
          </Dialog.Description>
          <div className="booking-actions">
            <Dialog.Close asChild>
              <button ref={keep} type="button" className="ui-button">
                Giữ đơn
              </button>
            </Dialog.Close>
            <Dialog.Close asChild>
              <button
                type="button"
                className="ui-button ui-button-danger"
                disabled={disabled}
                onClick={onCancel}
              >
                Xác nhận huỷ đơn
              </button>
            </Dialog.Close>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
