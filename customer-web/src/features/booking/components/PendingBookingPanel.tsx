import { ApiClientError } from "@car-rental/web-shared";
import * as Dialog from "@radix-ui/react-dialog";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import type { Booking } from "../api/customer-bookings";
import { depositWasDeclared } from "../booking-status";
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
    <div className="grid gap-4">
      <div className="rounded-xl bg-soft p-4">
        <p className="text-sm font-semibold">Thời gian giữ chỗ còn lại</p>
        {remaining === null ? (
          <p>Chưa có thông tin về hạn giữ chỗ.</p>
        ) : (
          <>
            <p
              role="timer"
              aria-label="Thời gian giữ chỗ còn lại"
              className="text-2xl font-semibold tabular-nums"
            >
              {formatCountdown(expired ? 0 : remaining)}
            </p>
            <p className="text-sm text-muted">
              Hạn giữ chỗ lúc {formatDateTime(booking.holdExpiresAt)} (giờ Việt
              Nam)
            </p>
          </>
        )}
        {expired && (
          <div className="mt-3 space-y-2">
            <p>
              Hạn giữ chỗ đã qua. Vui lòng chờ trạng thái đơn được cập nhật.
            </p>
            <button
              type="button"
              className="customer-button"
              disabled={disabled}
              onClick={onRefresh}
            >
              {reading ? "Đang cập nhật…" : "Cập nhật trạng thái"}
            </button>
          </div>
        )}
      </div>
      {declared && (
        <p className="font-semibold text-accent-strong">
          Đã báo chuyển cọc. Đang chờ kế toán đối chiếu.
        </p>
      )}
      {transfer && <DepositTransferDetails transfer={transfer} />}
      {booking.depositTransfer === null && (
        <p className="text-muted">
          Đơn này chưa có thông tin chuyển khoản cọc.
        </p>
      )}
      {failure === "BANK_ACCOUNT_REQUIRED" && (
        <Link
          to="/tai-khoan-ngan-hang"
          className="customer-button justify-self-start"
        >
          Đăng ký tài khoản ngân hàng
        </Link>
      )}
      <div className="flex flex-wrap gap-3">
        {transfer && !declared && booking.depositStatus === "PENDING" && (
          <button
            type="button"
            className="customer-button customer-button-primary"
            disabled={disabled}
            onClick={onDeclare}
          >
            Tôi đã chuyển khoản
          </button>
        )}
        <Dialog.Root>
          <Dialog.Trigger asChild>
            <button
              type="button"
              className="customer-button"
              disabled={disabled}
            >
              Huỷ đơn
            </button>
          </Dialog.Trigger>
          <Dialog.Portal>
            <Dialog.Overlay className="fixed inset-0 z-40 bg-ink/35" />
            <Dialog.Content className="customer-card fixed top-1/2 left-1/2 z-50 grid w-[calc(100%-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 gap-4">
              <Dialog.Title className="text-lg font-bold">
                Huỷ đơn {booking.code}?
              </Dialog.Title>
              <Dialog.Description>
                Chỗ giữ xe của đơn sẽ được giải phóng.
              </Dialog.Description>
              <div className="flex flex-wrap gap-3">
                <Dialog.Close asChild>
                  <button type="button" className="customer-button">
                    Giữ đơn
                  </button>
                </Dialog.Close>
                <Dialog.Close asChild>
                  <button
                    type="button"
                    className="customer-button customer-button-primary"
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
      </div>
      {working && <p role="status">Đang cập nhật đơn thuê…</p>}
    </div>
  );
}
