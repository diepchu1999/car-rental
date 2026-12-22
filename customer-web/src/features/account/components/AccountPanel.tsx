import { accountFields } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import {
  ProfilePage,
  ProfileSectionHeading,
} from "../../../shared/components/ProfilePage";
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

  const fields = account.data ? accountFields(account.data) : [];

  return (
    <ProfilePage
      title="Tài khoản của tôi"
      description="Thông tin dùng cho các chuyến đi của bạn."
      action={
        <button className="ui-button" type="button" onClick={onSignOut}>
          Đăng xuất
        </button>
      }
    >
      {account.isPending && (
        <p className="profile-section" role="status">
          Đang tải thông tin tài khoản…
        </p>
      )}
      {account.isError && (
        <PrivateApiError
          error={account.error}
          onSignIn={onSignIn}
          onRetry={() => void account.refetch()}
        />
      )}
      {account.isSuccess && (
        <>
          <section
            className="profile-section"
            aria-labelledby="account-details"
          >
            <ProfileSectionHeading
              icon="account"
              id="account-details"
              title="Thông tin tài khoản"
            />
            <dl className="profile-fields profile-identity">
              {fields.slice(0, 4).map(renderField)}
            </dl>
          </section>
          <section className="profile-section" aria-labelledby="account-terms">
            <ProfileSectionHeading
              icon="check"
              id="account-terms"
              title="Đồng ý điều khoản"
            />
            <dl className="profile-fields">
              {fields.slice(4).map(renderField)}
            </dl>
          </section>
        </>
      )}
    </ProfilePage>
  );
}

function renderField({
  label,
  value,
}: ReturnType<typeof accountFields>[number]) {
  return (
    <div key={label}>
      <dt>{label}</dt>
      <dd>{value}</dd>
    </div>
  );
}
