import * as Dialog from "@radix-ui/react-dialog";
import { Link, NavLink } from "react-router";

const routes = [
  { href: "/", label: "Tìm xe" },
  { href: "/don-cua-toi", label: "Đơn của tôi" },
  { href: "/giay-to", label: "Giấy tờ" },
  { href: "/tai-khoan-ngan-hang", label: "Ngân hàng" },
];

/** Điều hướng dùng chung, giữ đường dẫn khi khách mở một mục cần đăng nhập. */
export function AppHeader({ signedIn }: { signedIn: boolean }) {
  return (
    <header className="border-b border-line bg-white">
      <div className="mx-auto flex min-h-17 max-w-6xl items-center justify-between gap-3 px-4 sm:px-8">
        <Link to="/" className="shrink-0 text-lg font-extrabold tracking-tight">
          Car Rental<span className="text-accent">.</span>
        </Link>
        <nav
          className="hidden items-center gap-1 lg:flex"
          aria-label="Điều hướng chính"
        >
          {routes.map(({ href, label }) => (
            <NavLink
              key={href}
              to={href}
              end={href === "/"}
              className="customer-nav-link"
            >
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="flex shrink-0 items-center gap-2">
          <Link
            to="/tai-khoan"
            className="customer-button customer-button-primary"
          >
            {signedIn ? "Tài khoản" : "Đăng nhập"}
          </Link>
          <Dialog.Root>
            <Dialog.Trigger asChild>
              <button
                type="button"
                className="customer-button lg:hidden"
                aria-label="Mở menu"
              >
                Menu
              </button>
            </Dialog.Trigger>
            <Dialog.Portal>
              <Dialog.Overlay className="fixed inset-0 z-40 bg-ink/35" />
              <Dialog.Content
                aria-describedby={undefined}
                className="fixed inset-y-0 right-0 z-50 w-78 max-w-[90vw] overflow-y-auto overscroll-contain bg-white p-5 shadow-xl"
              >
                <div className="flex items-center justify-between gap-3 border-b border-line pb-4">
                  <Dialog.Title className="text-base font-bold">
                    Điều hướng
                  </Dialog.Title>
                  <Dialog.Close asChild>
                    <button type="button" className="customer-button">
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
                        className="customer-nav-link"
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
