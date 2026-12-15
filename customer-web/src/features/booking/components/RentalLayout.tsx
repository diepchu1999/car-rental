import type { ReactNode } from "react";
import { Link } from "react-router";
import "./RentalLayout.css";

/** Khung tiêu đề, mã và đường quay lại của báo giá và đơn thuê. */
export function RentalHeading({
  id,
  title,
  back,
  code,
  children,
}: {
  id: string;
  title: string;
  back?: { to: string; label: string };
  code?: string;
  children?: ReactNode;
}) {
  return (
    <div>
      {back && (
        <Link className="rental-back" to={back.to}>
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
          >
            <path d="M20 12H5m6-6-6 6 6 6" />
          </svg>
          {back.label}
        </Link>
      )}
      <header className="rental-heading">
        <div>
          <h1 id={id} className="ui-title">
            {title}
          </h1>
          {code && <p className="rental-reference">{code}</p>}
        </div>
        {children}
      </header>
    </div>
  );
}

export function RentalLoading({ message }: { message: string }) {
  return (
    <div>
      <p role="status" className="text-sm text-muted">
        {message}
      </p>
      <div className="rental-content rental-skeleton" aria-hidden="true">
        <div className="ui-card">
          <span />
          <span />
          <span />
        </div>
        <div className="ui-card">
          <span />
          <span />
          <span />
          <span />
          <span />
        </div>
      </div>
    </div>
  );
}
