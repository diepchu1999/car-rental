import { ApiClientError, ErrorPanel } from "@car-rental/web-shared";

export function PrivateApiError({
  error,
  onSignIn,
  onRetry,
}: {
  error: unknown;
  onSignIn: () => void;
  onRetry?: () => void;
}) {
  const signIn =
    error instanceof ApiClientError && error.code === "UNAUTHENTICATED";
  const action = signIn ? onSignIn : onRetry;
  return (
    <ErrorPanel error={error}>
      {action && (
        <button type="button" className="customer-button mt-3" onClick={action}>
          {signIn ? "Đăng nhập lại" : "Thử lại"}
        </button>
      )}
    </ErrorPanel>
  );
}
