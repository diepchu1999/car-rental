import {
  accountFields,
  ApiClientError,
  ErrorPanel,
} from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { Button, Card, Descriptions, Spin, Typography } from "antd";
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
    <Card className="staff-card">
      <div className="staff-card-heading">
        <Typography.Title level={1}>Tài khoản nhân viên</Typography.Title>
        <Button onClick={onSignOut}>Đăng xuất</Button>
      </div>
      {account.isPending && (
        <div role="status">
          <Spin size="small" /> Đang tải thông tin tài khoản…
        </div>
      )}
      {account.isError && (
        <ErrorPanel error={account.error}>
          <Button
            onClick={needsSignIn ? onSignIn : () => void account.refetch()}
          >
            {needsSignIn ? "Đăng nhập lại" : "Thử lại"}
          </Button>
        </ErrorPanel>
      )}
      {account.isSuccess && (
        <Descriptions
          bordered
          layout="vertical"
          column={{ xs: 1, sm: 2, md: 3 }}
          items={accountFields(account.data).map(({ label, value }) => ({
            key: label,
            label,
            children: value,
          }))}
        />
      )}
    </Card>
  );
}
