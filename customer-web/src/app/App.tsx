import { ErrorPanel, useWebSession } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useRef } from "react";
import {
  BrowserRouter,
  Link,
  Route,
  Routes,
  matchPath,
  useLocation,
  useNavigate,
} from "react-router";
import { AccountPanel } from "../features/account/components/AccountPanel";
import { BankAccountPage } from "../features/bank-account/components/BankAccountPage";
import { BookingDetailPage } from "../features/booking/components/BookingDetailPage";
import { BookingListPage } from "../features/booking/components/BookingListPage";
import { QuotePage } from "../features/booking/components/QuotePage";
import { DocumentsPage } from "../features/documents/components/DocumentsPage";
import { SearchPage } from "../features/search/components/SearchPage";
import { takeReturnPath, withReturnPath } from "../lib/return-path";
import { AppHeader } from "./AppHeader";

const privatePageTitles = [
  ["/tai-khoan", "Tài khoản của tôi"],
  ["/bao-gia/:code?", "Báo giá"],
  ["/don-cua-toi/:code", "Chi tiết đơn thuê"],
  ["/don-cua-toi", "Đơn của tôi"],
  ["/giay-to", "Giấy tờ"],
  ["/tai-khoan-ngan-hang", "Tài khoản ngân hàng"],
] as const;

function PageTitle({ signedIn }: { signedIn: boolean }) {
  const { pathname } = useLocation();
  const privatePage = privatePageTitles.find(([pattern]) =>
    matchPath(pattern, pathname),
  );
  let title = "Không tìm thấy trang";
  if (privatePage) title = signedIn ? privatePage[1] : "Đăng nhập";
  else if (matchPath("/", pathname)) title = "Tìm xe";
  else if (matchPath("/auth/callback", pathname)) title = "Đăng nhập";

  useEffect(() => {
    document.title = `${title} | AresOto`;
  }, [title]);

  return null;
}

function Login({
  onSignIn,
  working,
}: {
  onSignIn: () => void;
  working: boolean;
}) {
  return (
    <section className="ui-card mx-auto max-w-md" aria-labelledby="login-title">
      <h1 id="login-title" className="ui-title">
        Đăng nhập
      </h1>
      <p className="mt-3 text-muted">Dùng số điện thoại để nhận mã xác minh.</p>
      <button
        type="button"
        className="ui-button ui-button-primary mt-6 w-full"
        disabled={working}
        onClick={onSignIn}
      >
        Đăng nhập bằng số điện thoại
      </button>
    </section>
  );
}

function AuthCallback() {
  const navigate = useNavigate();
  const handled = useRef(false);
  useEffect(() => {
    if (handled.current) return;
    handled.current = true;
    void navigate(takeReturnPath(), { replace: true });
  }, [navigate]);
  return <p role="status">Đang trở về trang trước…</p>;
}

/** Khung dùng chung của app khách, giữ tìm xe công khai và phục hồi phiên đúng client. */
export function App({ services }: { services: WebServices }) {
  const queryClient = useQueryClient();
  const auth = useMemo(() => withReturnPath(services.auth), [services.auth]);
  const session = useWebSession(auth, () => queryClient.clear());

  // Keycloak cần URL gốc của callback trước khi router đọc và thay đổi URL.
  if (session.status === "checking") {
    return (
      <main className="app-main">
        <p role="status">Đang kiểm tra phiên đăng nhập…</p>
      </main>
    );
  }

  const signedIn = session.status === "signedIn";
  const login = <Login onSignIn={session.signIn} working={session.working} />;

  return (
    <BrowserRouter>
      <PageTitle signedIn={signedIn} />
      <a
        href="#noi-dung"
        className="sr-only focus:not-sr-only focus:absolute focus:z-60 focus:min-h-11 focus:bg-surface focus:p-3"
      >
        Đến nội dung chính
      </a>
      <AppHeader signedIn={signedIn} />
      <main id="noi-dung" className="app-main" tabIndex={-1}>
        {session.error !== null && (
          <div className="mx-auto mb-5 max-w-xl">
            <ErrorPanel error={session.error} />
          </div>
        )}
        <Routes>
          <Route index element={<SearchPage api={services.api} />} />
          <Route
            path="/tai-khoan"
            element={
              signedIn ? (
                <AccountPanel
                  api={services.api}
                  onSignOut={session.signOut}
                  onSignIn={session.signIn}
                />
              ) : (
                login
              )
            }
          />
          <Route
            path="/bao-gia/:code?"
            element={
              signedIn ? (
                <QuotePage api={services.api} onSignIn={session.signIn} />
              ) : (
                login
              )
            }
          />
          <Route
            path="/don-cua-toi/:code"
            element={
              signedIn ? (
                <BookingDetailPage
                  api={services.api}
                  onSignIn={session.signIn}
                />
              ) : (
                login
              )
            }
          />
          <Route
            path="/don-cua-toi"
            element={
              signedIn ? (
                <BookingListPage api={services.api} onSignIn={session.signIn} />
              ) : (
                login
              )
            }
          />
          <Route
            path="/giay-to"
            element={
              signedIn ? (
                <DocumentsPage api={services.api} onSignIn={session.signIn} />
              ) : (
                login
              )
            }
          />
          <Route
            path="/tai-khoan-ngan-hang"
            element={
              signedIn ? (
                <BankAccountPage api={services.api} onSignIn={session.signIn} />
              ) : (
                login
              )
            }
          />
          <Route path="/auth/callback" element={<AuthCallback />} />
          <Route
            path="*"
            element={
              <section className="ui-card">
                <h1 className="ui-title">Không tìm thấy trang</h1>
                <Link to="/" className="ui-button ui-button-primary mt-6">
                  Về trang tìm xe
                </Link>
              </section>
            }
          />
        </Routes>
      </main>
    </BrowserRouter>
  );
}
