import { ErrorPanel, useWebSession } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQueryClient } from "@tanstack/react-query";
import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import { AccountPanel } from "../features/account/components/AccountPanel";

export function App({ services }: { services: WebServices }) {
  const queryClient = useQueryClient();
  const session = useWebSession(services.auth, () => queryClient.clear());

  return (
    <div className="customer-shell">
      <header className="customer-header">
        <span className="customer-brand">Car Rental</span>
        <span className="customer-area">Khách thuê</span>
      </header>
      <main className="customer-main">
        {session.status === "checking" ? (
          <p role="status">Đang kiểm tra phiên đăng nhập…</p>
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
                    <section
                      className="customer-card customer-login"
                      aria-labelledby="login-title"
                    >
                      <h1 id="login-title">Đăng nhập</h1>
                      <p>Dùng số điện thoại để nhận mã xác minh.</p>
                      {session.error !== null && (
                        <ErrorPanel error={session.error} />
                      )}
                      <button
                        className="customer-primary"
                        disabled={session.working}
                        onClick={session.signIn}
                      >
                        Đăng nhập bằng số điện thoại
                      </button>
                    </section>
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
      </main>
    </div>
  );
}
