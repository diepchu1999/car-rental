import { ApiClientError, messageForErrorCode } from "@car-rental/web-shared";
import { Children, useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { createPortal } from "react-dom";
import "./Notification.css";

const successDurationMs = 6_000;

interface NoticeProps {
  message: string;
  tone: "error" | "success";
  children?: ReactNode;
  event?: unknown;
}

function Notification({
  message,
  tone,
  children,
  requestId,
  event = message,
}: NoticeProps & { requestId?: string }) {
  const [dismissed, setDismissed] = useState<{ event: unknown } | null>(null);
  const [hovered, setHovered] = useState(false);
  const [focused, setFocused] = useState(false);
  const returnFocus = useRef<HTMLElement | null>(null);
  const visible = dismissed === null || !Object.is(dismissed.event, event);
  const success = tone === "success";
  const actions = Children.toArray(children);

  useEffect(() => {
    const active = document.activeElement;
    returnFocus.current = active instanceof HTMLElement ? active : null;
  }, [event]);

  useEffect(() => {
    if (!visible || !success || hovered || focused) return;
    const timer = window.setTimeout(() => {
      setDismissed({ event });
    }, successDurationMs);
    return () => window.clearTimeout(timer);
  }, [event, focused, hovered, success, visible]);

  if (!visible) {
    return actions.length > 0 ? (
      <div className="notification-actions">{actions}</div>
    ) : null;
  }

  function dismiss() {
    setDismissed({ event });
    setHovered(false);
    setFocused(false);
    if (returnFocus.current?.isConnected) returnFocus.current.focus();
  }

  return createPortal(
    <div
      className="notification-card"
      data-tone={tone}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onFocus={() => setFocused(true)}
      onBlur={({ currentTarget, relatedTarget }) => {
        if (!currentTarget.contains(relatedTarget)) setFocused(false);
      }}
    >
      <div
        className="notification-message"
        role={success ? "status" : "alert"}
        aria-atomic="true"
      >
        <p>{message}</p>
        {requestId && (
          <p className="notification-reference">Mã truy vết {requestId}</p>
        )}
      </div>
      <button
        type="button"
        className="ui-button notification-close"
        aria-label="Đóng thông báo"
        onClick={dismiss}
      >
        <svg
          width="20"
          height="20"
          viewBox="0 0 20 20"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          aria-hidden="true"
        >
          <path d="m5 5 10 10M15 5 5 15" />
        </svg>
      </button>
      {actions.length > 0 && (
        <div className="notification-actions">{actions}</div>
      )}
    </div>,
    document.getElementById("notifications") ?? document.body,
  );
}

/** Hiện kết quả thao tác hoặc lỗi nhập liệu bằng thông báo nổi. */
export function NoticeNotification(props: NoticeProps) {
  return <Notification {...props} />;
}

/** Hiện lỗi từ bảng thông báo tiếng Việt và giữ mã truy vết của API. */
export function ErrorNotification({
  error,
  children,
}: {
  error: unknown;
  children?: ReactNode;
}) {
  const apiError = error instanceof ApiClientError ? error : undefined;
  return (
    <Notification
      tone="error"
      message={messageForErrorCode(apiError?.code ?? "INTERNAL_ERROR")}
      requestId={apiError?.requestId}
      event={error}
    >
      {children}
    </Notification>
  );
}
