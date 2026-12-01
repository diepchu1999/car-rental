import type { ReactNode } from "react";
import { ApiClientError } from "../api/api-client.js";
import { messageForErrorCode } from "../api/error-messages.js";

export function ErrorPanel({
  error,
  children,
}: {
  error: unknown;
  children?: ReactNode;
}) {
  const apiError = error instanceof ApiClientError ? error : undefined;
  return (
    <section className="portal-error" role="alert">
      <p>{messageForErrorCode(apiError?.code ?? "INTERNAL_ERROR")}</p>
      {apiError?.requestId && (
        <p className="portal-error-reference">
          Mã truy vết {apiError.requestId}
        </p>
      )}
      {children}
    </section>
  );
}
