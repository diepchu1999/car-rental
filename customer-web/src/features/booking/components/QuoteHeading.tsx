import { Link } from "react-router";
import { searchReturnPath } from "../quote-selection";

export function QuoteHeading({
  search,
  code,
  valid = false,
  back = true,
}: {
  search: string;
  code?: string;
  valid?: boolean;
  back?: boolean;
}) {
  return (
    <div>
      {back && (
        <Link className="quote-back" to={searchReturnPath(search)}>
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
          Về trang tìm xe
        </Link>
      )}
      <header className="quote-heading">
        <div>
          <h1 id="quote-title" className="ui-title">
            Báo giá
          </h1>
          {code && <p className="quote-reference">{code}</p>}
        </div>
        {valid && <p className="quote-validity">Còn hiệu lực</p>}
      </header>
    </div>
  );
}
