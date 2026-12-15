import { useWebSession } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useRef } from "react";
import {
  BrowserRouter,
  Link,
  NavLink,
  Outlet,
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
import { ErrorNotification } from "../shared/components/Notification";
import { ProfileIcon, SystemPanel } from "../shared/components/ProfilePage";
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

function ProfileLayout() {
  return (
    <div className="profile-layout">
      <nav className="profile-nav" aria-label="Hồ sơ khách thuê">
        <p className="mb-2 hidden px-2.5 text-sm font-semibold text-muted min-[801px]:block">
          Hồ sơ khách thuê
        </p>
        <NavLink to="/tai-khoan" end>
          <ProfileIcon name="account" />
          Tài khoản của tôi
        </NavLink>
        <NavLink to="/giay-to" end>
          <ProfileIcon name="document" />
          Giấy tờ
        </NavLink>
        <NavLink to="/tai-khoan-ngan-hang" end>
          <ProfileIcon name="bank" />
          Tài khoản ngân hàng
        </NavLink>
      </nav>
      <Outlet />
    </div>
  );
}

function Login({
  onSignIn,
  working,
}: {
  onSignIn: () => void;
  working: boolean;
}) {
  return (
    <SystemPanel
      state="login"
      title="Đăng nhập"
      description="Dùng số điện thoại để nhận mã xác minh."
    >
      <button
        type="button"
        className="ui-button ui-button-primary"
        disabled={working}
        onClick={onSignIn}
      >
        Đăng nhập bằng số điện thoại <ProfileIcon name="arrow" />
      </button>
    </SystemPanel>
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
  return <SystemPanel state="loading" title="Đang trở về trang trước…" />;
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
        <SystemPanel state="loading" title="Đang kiểm tra phiên đăng nhập…" />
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
        {session.error !== null && <ErrorNotification error={session.error} />}
        <Routes>
          <Route index element={<SearchPage api={services.api} />} />
          <Route element={signedIn ? <ProfileLayout /> : login}>
            <Route
              path="/tai-khoan"
              element={
                <AccountPanel
                  api={services.api}
                  onSignOut={session.signOut}
                  onSignIn={session.signIn}
                />
              }
            />
            <Route
              path="/giay-to"
              element={
                <DocumentsPage api={services.api} onSignIn={session.signIn} />
              }
            />
            <Route
              path="/tai-khoan-ngan-hang"
              element={
                <BankAccountPage api={services.api} onSignIn={session.signIn} />
              }
            />
          </Route>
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
          <Route path="/auth/callback" element={<AuthCallback />} />
          <Route
            path="*"
            element={
              <SystemPanel state="notFound" title="Không tìm thấy trang">
                <Link to="/" className="ui-button ui-button-primary">
                  Về trang tìm xe <ProfileIcon name="arrow" />
                </Link>
              </SystemPanel>
            }
          />
        </Routes>
      </main>
    </BrowserRouter>
  );
}
