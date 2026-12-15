import type { ReactNode } from "react";
import "./ProfilePage.css";

const paths = {
  account:
    "M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM4 21v-1a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v1",
  document: "M5 3h9l5 5v13H5zM14 3v6h5M9 13h6m-6 4h4",
  bank: "m2 9 10-6 10 6H2Zm3 3v6m5-6v6m4-6v6m5-6v6M2 21h20",
  car: "m3 13 4-8h10l4 8v7h-3v-2H6v2H3zm1-1h16m-14 3h2m8 0h2",
  check: "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0Zm-13 0 3 3 5-6",
  clock: "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0Zm-9-5v5l3 2",
  lock: "M5 10h14v11H5zM8 10V7a4 4 0 0 1 8 0v3m-4 5v2",
  pin: "M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 0 1 16 0Zm-5 0a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z",
  upload: "M12 16V3m-6 6 6-6 6 6M4 15v6h16v-6",
  refresh:
    "M20 4v6h-6M4 20v-6h6M4 9a8.5 8.5 0 0 1 16 1M4 14a8.5 8.5 0 0 0 16 1",
  arrow: "M4 12h16m-6-6 6 6-6 6",
};

type IconName = keyof typeof paths;

export function ProfileIcon({ name }: { name: IconName }) {
  return (
    <svg
      aria-hidden="true"
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d={paths[name]} />
    </svg>
  );
}

/** Tiêu đề và tờ hồ sơ chung cho tài khoản, giấy tờ và ngân hàng. */
export function ProfilePage({
  title,
  description,
  action,
  children,
}: {
  title: string;
  description: string;
  action?: ReactNode;
  children: ReactNode;
}) {
  return (
    <section className="min-w-0" aria-labelledby="profile-title">
      <header className="profile-heading">
        <div>
          <h1 id="profile-title">{title}</h1>
          <p className="mt-2 text-muted">{description}</p>
        </div>
        {action}
      </header>
      <div className="profile-sheet">{children}</div>
    </section>
  );
}

export function ProfileSectionHeading({
  icon,
  title,
  id,
  children,
}: {
  icon: IconName;
  title: string;
  id?: string;
  children?: ReactNode;
}) {
  return (
    <header className="profile-section-heading">
      <span className="profile-icon">
        <ProfileIcon name={icon} />
      </span>
      <h2 id={id}>{title}</h2>
      {children}
    </header>
  );
}

/** Khung chờ có thể hiển thị trước cả khi router khởi tạo phiên OIDC. */
export function SystemPanel({
  title,
  state,
  description,
  children,
}: {
  title: string;
  state: "loading" | "login" | "notFound";
  description?: string;
  children?: ReactNode;
}) {
  return (
    <section
      className="profile-sheet system-panel"
      aria-labelledby="system-title"
    >
      <div className="mb-6 flex items-center justify-between">
        <span className="profile-icon">
          <ProfileIcon
            name={
              state === "loading" ? "clock" : state === "login" ? "lock" : "pin"
            }
          />
        </span>
        {state === "notFound" && (
          <span className="font-display text-3xl font-semibold text-muted">
            404
          </span>
        )}
      </div>
      <div role={state === "loading" ? "status" : undefined}>
        <h1 id="system-title">{title}</h1>
        {description && <p className="mt-2 text-muted">{description}</p>}
      </div>
      {children && (
        <div className="mt-6 border-t border-dashed border-line pt-5">
          {children}
        </div>
      )}
    </section>
  );
}
