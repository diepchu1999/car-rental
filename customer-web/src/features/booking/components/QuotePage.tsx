import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { createQuote, readQuote } from "../api/customer-bookings";
import type { QuoteInput } from "../api/customer-bookings";
import { readQuoteSelection, searchReturnPath } from "../quote-selection";
import { QuoteOffer } from "./QuoteOffer";

type PageProps = { api: WebServices["api"]; onSignIn: () => void };

function NewQuote({
  api,
  onSignIn,
  selection,
  search,
}: PageProps & { selection: QuoteInput; search: string }) {
  const navigate = useNavigate();
  const request = useRef<Promise<string> | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    // StrictMode đăng ký lại effect, dùng chung yêu cầu của lần mở trang này.
    request.current ??= createQuote(api, selection);
    void request.current.then(
      (code) => {
        if (active) {
          void navigate(`/bao-gia/${encodeURIComponent(code)}${search}`, {
            replace: true,
          });
        }
      },
      (failure: unknown) => {
        if (active) setError(failure);
      },
    );
    return () => {
      active = false;
    };
  }, [api, attempt, navigate, search, selection]);

  function retry() {
    request.current = null;
    setError(null);
    setAttempt((previous) => previous + 1);
  }

  return error === null ? (
    <p role="status">Đang tạo báo giá…</p>
  ) : (
    <PrivateApiError error={error} onSignIn={onSignIn} onRetry={retry} />
  );
}

function SavedQuote({
  api,
  onSignIn,
  code,
  search,
}: PageProps & { code: string; search: string }) {
  const quote = useQuery({
    queryKey: ["customer", "quote", code],
    queryFn: ({ signal }) => readQuote(api, code, signal),
    // Giữ ý định đặt xe đang mở khi mạng chập chờn. Mở lại trang vẫn đọc báo giá.
    refetchOnReconnect: false,
    refetchOnWindowFocus: false,
    retry: false,
  });
  if (quote.isError) {
    return (
      <PrivateApiError
        error={quote.error}
        onSignIn={onSignIn}
        onRetry={() => void quote.refetch()}
      />
    );
  }
  if (!quote.data) return <p role="status">Đang tải báo giá…</p>;

  return (
    <QuoteOffer
      key={code}
      api={api}
      onSignIn={onSignIn}
      code={code}
      quote={quote.data}
      search={search}
    />
  );
}

/** Báo giá riêng của khách, dùng mã trên URL để đọc lại sau khi tải trang. */
export function QuotePage({ api, onSignIn }: PageProps) {
  const { code } = useParams<{ code: string }>();
  const { search } = useLocation();
  const selection = code ? null : readQuoteSelection(search);

  return (
    <section className="customer-card mx-auto max-w-2xl space-y-5">
      <h1 className="customer-title">Báo giá</h1>
      {code ? (
        <SavedQuote api={api} onSignIn={onSignIn} code={code} search={search} />
      ) : selection ? (
        <NewQuote
          key={search}
          api={api}
          onSignIn={onSignIn}
          selection={selection}
          search={search}
        />
      ) : (
        <p className="text-muted">Chọn xe và thời gian thuê để xem báo giá.</p>
      )}
      {!code && (
        <Link className="customer-button" to={searchReturnPath(search)}>
          Về trang tìm xe
        </Link>
      )}
    </section>
  );
}
