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
    <section className="customer-card" aria-labelledby="account-title">
      <div className="customer-card-heading">
        <h1 id="account-title">Tài khoản của tôi</h1>
        <button className="customer-secondary" onClick={onSignOut}>
          Đăng xuất
        </button>
      </div>
      {account.isPending && <p role="status">Đang tải thông tin tài khoản…</p>}
      {account.isError && (
        <ErrorPanel error={account.error}>
          <button
            className="customer-secondary"
            onClick={needsSignIn ? onSignIn : () => void account.refetch()}
          >
            {needsSignIn ? "Đăng nhập lại" : "Thử lại"}
          </button>
        </ErrorPanel>
      )}
      {account.isSuccess && (
        <dl className="customer-account">
          {accountFields(account.data).map(({ label, value }) => (
            <div key={label}>
              <dt>{label}</dt>
              <dd>{value}</dd>
            </div>
          ))}
        </dl>
      )}
    </section>
  );
}
