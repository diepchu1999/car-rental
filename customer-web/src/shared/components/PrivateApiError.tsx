import { ApiClientError } from "@car-rental/web-shared";
import type { ReactNode } from "react";
import { ErrorNotification } from "./Notification";

export function PrivateApiError({
  error,
  onSignIn,
  onRetry,
  children,
}: {
  error: unknown;
  onSignIn: () => void;
  onRetry?: () => void;
  children?: ReactNode;
}) {
  const signIn =
    error instanceof ApiClientError && error.code === "UNAUTHENTICATED";
  const action = signIn ? onSignIn : onRetry;
  return (
    <ErrorNotification error={error}>
      {action && (
        <button type="button" className="ui-button" onClick={action}>
          {signIn ? "Đăng nhập lại" : "Thử lại"}
        </button>
      )}
      {children}
    </ErrorNotification>
  );
}
