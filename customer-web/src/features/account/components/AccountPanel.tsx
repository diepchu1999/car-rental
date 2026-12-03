import {
  accountFields,
  ApiClientError,
  ErrorPanel,
} from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { currentAccountQuery } from "../api/current-account";

export function AccountPanel({
  api,
  onSignOut,
  onSignIn,
}: {
  api: WebServices["api"];
  onSignOut: () => void;
  onSignIn: () => void;
}) {
  const account = useQuery(currentAccountQuery(api));
  const needsSignIn =
    account.error instanceof ApiClientError &&
    account.error.code === "UNAUTHENTICATED";

  return (
    <section
      className="customer-card mx-auto max-w-3xl"
      aria-labelledby="account-title"
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h1 id="account-title" className="customer-title">
          Tài khoản của tôi
        </h1>
        <button className="customer-button" type="button" onClick={onSignOut}>
          Đăng xuất
        </button>
      </div>
      {account.isPending && (
        <p className="mt-5" role="status">
          Đang tải thông tin tài khoản…
        </p>
      )}
      {account.isError && (
        <div className="mt-5">
          <ErrorPanel error={account.error}>
            <button
              className="customer-button"
              type="button"
              onClick={needsSignIn ? onSignIn : () => void account.refetch()}
            >
              {needsSignIn ? "Đăng nhập lại" : "Thử lại"}
            </button>
          </ErrorPanel>
        </div>
      )}
      {account.isSuccess && (
        <dl className="mt-6 grid gap-px overflow-hidden rounded-xl border border-line bg-line sm:grid-cols-2">
          {accountFields(account.data).map(({ label, value }) => (
            <div
              key={label}
              className="min-w-0 bg-surface px-4 py-3 wrap-anywhere"
            >
              <dt className="mb-1 text-sm text-muted">{label}</dt>
              <dd className="font-semibold">{value}</dd>
            </div>
          ))}
        </dl>
      )}
    </section>
  );
}
