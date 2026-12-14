import type { WebServices } from "@car-rental/web-shared";
import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { useLocation, useNavigate, useParams } from "react-router";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { createQuote, readQuote } from "../api/customer-bookings";
import type { QuoteInput } from "../api/customer-bookings";
import { readQuoteSelection } from "../quote-selection";
import { QuoteHeading } from "./QuoteHeading";
import { QuoteOffer } from "./QuoteOffer";
import "./QuotePage.css";

type PageProps = { api: WebServices["api"]; onSignIn: () => void };

function QuoteLoading({ message }: { message: string }) {
  return (
    <div>
      <p role="status" className="text-sm text-muted">
        {message}
      </p>
      <div className="quote-content quote-skeleton" aria-hidden="true">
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
    <QuoteLoading message="Đang tạo báo giá…" />
  ) : (
    <div className="quote-feedback">
      <PrivateApiError error={error} onSignIn={onSignIn} onRetry={retry} />
    </div>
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
      <>
        <QuoteHeading search={search} />
        <div className="quote-feedback">
          <PrivateApiError
            error={quote.error}
            onSignIn={onSignIn}
            onRetry={() => void quote.refetch()}
          />
        </div>
      </>
    );
  }
  if (!quote.data) {
    return (
      <>
        <QuoteHeading search={search} />
        <QuoteLoading message="Đang tải báo giá…" />
      </>
    );
  }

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
    <section className="quote-page" aria-labelledby="quote-title">
      {code ? (
        <SavedQuote api={api} onSignIn={onSignIn} code={code} search={search} />
      ) : (
        <>
          <QuoteHeading search={search} />
          {selection ? (
            <NewQuote
              key={search}
              api={api}
              onSignIn={onSignIn}
              selection={selection}
              search={search}
            />
          ) : (
            <div className="ui-card">
              <p className="text-muted">
                Chọn xe và thời gian thuê để xem báo giá.
              </p>
            </div>
          )}
        </>
      )}
    </section>
  );
}
