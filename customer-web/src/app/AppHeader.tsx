import * as Dialog from "@radix-ui/react-dialog";
import { Link, NavLink } from "react-router";
import logo from "../assets/logo.svg";

const routes = [
  { href: "/", label: "Tìm xe" },
  { href: "/don-cua-toi", label: "Đơn của tôi" },
  { href: "/giay-to", label: "Giấy tờ" },
  { href: "/tai-khoan-ngan-hang", label: "Ngân hàng" },
];

/** Điều hướng dùng chung, giữ đường dẫn khi khách mở một mục cần đăng nhập. */
export function AppHeader({ signedIn }: { signedIn: boolean }) {
  return (
    <header className="border-b border-line bg-surface">
      <div className="mx-auto flex min-h-16 max-w-7xl items-center justify-between gap-2 px-4 sm:gap-4 sm:px-8 min-[801px]:min-h-20">
        <Link
          to="/"
          aria-label="AresOto · Trang tìm xe"
          className="flex min-h-11 shrink-0 items-center gap-2 font-display text-[1.75rem] leading-none font-bold tracking-[-0.045em] sm:text-[2rem]"
        >
          <img alt="" src={logo} width="33" height="38" />
          AresOto
        </Link>
        <nav
          className="hidden items-stretch gap-1 self-stretch min-[801px]:flex lg:gap-3"
          aria-label="Điều hướng chính"
        >
          {routes.map(({ href, label }) => (
            <NavLink
              key={href}
              to={href}
              end={href === "/"}
              className="ui-nav-link ui-nav-link-top"
            >
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="flex shrink-0 items-center gap-2">
          <Link to="/tai-khoan" className="ui-button">
            {signedIn ? "Tài khoản" : "Đăng nhập"}
          </Link>
          <Dialog.Root>
            <Dialog.Trigger asChild>
              <button
                type="button"
                className="ui-button w-11 px-0 min-[801px]:hidden"
                aria-label="Mở menu"
              >
                <svg
                  width="22"
                  height="22"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2"
                  strokeLinecap="round"
                  aria-hidden="true"
                >
                  <path d="M3 5h18M3 12h18M3 19h18" />
                </svg>
              </button>
            </Dialog.Trigger>
            <Dialog.Portal>
              <Dialog.Overlay className="ui-dialog-overlay" />
              <Dialog.Content
                aria-describedby={undefined}
                className="ui-dialog fixed top-1/2 left-1/2 z-50 max-h-[90dvh] w-[calc(100%-2rem)] max-w-sm -translate-1/2 overflow-y-auto overscroll-contain p-5"
              >
                <div className="flex items-center justify-between gap-3 border-b border-line pb-4">
                  <Dialog.Title className="font-display text-2xl font-semibold">
                    Điều hướng
                  </Dialog.Title>
                  <Dialog.Close asChild>
                    <button type="button" className="ui-button">
                      Đóng
                    </button>
                  </Dialog.Close>
                </div>
                <nav
                  className="mt-4 grid gap-1"
                  aria-label="Điều hướng trên điện thoại"
                >
                  {routes.map(({ href, label }) => (
                    <Dialog.Close asChild key={href}>
                      <NavLink
                        to={href}
                        end={href === "/"}
                        className="ui-nav-link"
                      >
                        {label}
                      </NavLink>
                    </Dialog.Close>
                  ))}
                </nav>
              </Dialog.Content>
            </Dialog.Portal>
          </Dialog.Root>
        </div>
      </div>
    </header>
  );
}
