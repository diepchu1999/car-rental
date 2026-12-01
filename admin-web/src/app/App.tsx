import { ErrorPanel, useWebSession } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQueryClient } from "@tanstack/react-query";
import { Button, Card, Layout, Spin, Typography } from "antd";
import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import { AccountPanel } from "../features/account/components/AccountPanel";

export function App({ services }: { services: WebServices }) {
  const queryClient = useQueryClient();
  const session = useWebSession(services.auth, () => queryClient.clear());

  return (
    <Layout className="staff-shell">
      <Layout.Header className="staff-header">
        <span className="staff-brand">Car Rental</span>
        <span className="staff-area">Nhân viên</span>
      </Layout.Header>
      <Layout.Content className="staff-main">
        {session.status === "checking" ? (
          <div role="status">
            <Spin size="small" /> Đang kiểm tra phiên đăng nhập…
          </div>
        ) : (
          <BrowserRouter>
            <Routes>
              <Route
                path="/"
                element={
                  session.status === "signedIn" ? (
                    <AccountPanel
                      api={services.api}
                      onSignOut={session.signOut}
                      onSignIn={session.signIn}
                    />
                  ) : (
                    <Card className="staff-card staff-login">
                      <Typography.Title level={1}>
                        Đăng nhập nhân viên
                      </Typography.Title>
                      <Typography.Paragraph type="secondary">
                        Dùng tài khoản nhân viên đã được cấp. Bạn sẽ cần mật
                        khẩu và mã SMS.
                      </Typography.Paragraph>
                      {session.error !== null && (
                        <ErrorPanel error={session.error} />
                      )}
                      <Button
                        block
                        size="large"
                        type="primary"
                        loading={session.working}
                        onClick={session.signIn}
                      >
                        Đăng nhập
                      </Button>
                    </Card>
                  )
                }
              />
              <Route
                path="/auth/callback"
                element={<Navigate to="/" replace />}
              />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </BrowserRouter>
        )}
      </Layout.Content>
    </Layout>
  );
}
