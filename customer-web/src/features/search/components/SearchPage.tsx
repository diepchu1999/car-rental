import type { WebServices } from "@car-rental/web-shared";
import { useInfiniteQuery } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { ErrorNotification } from "../../../shared/components/Notification";
import { searchVehicles } from "../api/search-vehicles";
import {
  readRentalPeriod,
  readSearchQuery,
  rentalPeriodError,
  vietnamMidnight,
} from "../search-criteria";
import type { SearchBranch, SearchQuery, SearchVehicle } from "../types";
import { SearchForm } from "./SearchForm";
import { SearchGuide } from "./SearchGuide";
import "./SearchPage.css";
import { SearchResults } from "./SearchResults";

function parseCriteria(params: URLSearchParams) {
  let query: SearchQuery | null = null;
  let error: unknown;
  try {
    query = readSearchQuery(params);
  } catch (failure) {
    error = failure;
  }
  return { query, error, initialPeriod: readRentalPeriod(params) };
}

function useVietnamToday() {
  const [today, setToday] = useState(vietnamMidnight);
  useEffect(() => {
    const tomorrow = vietnamMidnight(today.getTime());
    tomorrow.setDate(tomorrow.getDate() + 1);
    const timer = window.setTimeout(
      () => setToday(vietnamMidnight()),
      tomorrow.getTime() - Date.now(),
    );
    return () => window.clearTimeout(timer);
  }, [today]);
  return today;
}

function resultItems(items: readonly SearchVehicle[]) {
  const seen = new Set<string>();
  return items.filter(({ code }) => {
    if (code === undefined) return true;
    if (seen.has(code)) return false;
    seen.add(code);
    return true;
  });
}

/** Trang tìm xe công khai BR-125/126. Backend quyết điều kiện thuê, tiền và thứ tự kết quả. */
export function SearchPage({ api }: { api: WebServices["api"] }) {
  const [params, setSearchParams] = useSearchParams();
  const key = params.toString();
  const today = useVietnamToday();
  const {
    query: requested,
    error: criteriaError,
    initialPeriod,
  } = useMemo(() => parseCriteria(params), [params]);
  // URL cũ hoặc đảo ngày cũng phải qua kiểm tra trước lần tìm tự động.
  const query = rentalPeriodError(initialPeriod, today) ? null : requested;
  const results = useInfiniteQuery({
    queryKey: ["public", "vehicles", query],
    enabled: query !== null,
    initialPageParam: undefined as string | undefined,
    queryFn: ({ pageParam, signal }) => {
      if (query === null) throw new Error("Search requires complete criteria.");
      return searchVehicles(api, { ...query, cursor: pageParam }, signal);
    },
    getNextPageParam: (lastPage) => lastPage.nextCursor ?? undefined,
    retry: false,
  });

  const vehicles = resultItems(
    results.data?.pages.flatMap((page) => page.items) ?? [],
  );
  const branches = new Map<string, SearchBranch>();
  for (const { branch } of vehicles) {
    if (branch) branches.set(branch.code, branch);
  }

  function submit(next: URLSearchParams) {
    if (next.toString() === key && query !== null) void results.refetch();
    else setSearchParams(next);
  }

  return (
    <div className="grid gap-6">
      <SearchForm
        key={key}
        initial={params}
        initialPeriod={initialPeriod}
        today={today}
        branches={[...branches.values()]}
        query={query}
        onSearch={submit}
      >
        {results.isPending && (
          <>
            <p role="status">Đang tìm xe…</p>
            <div className="search-skeleton" aria-hidden="true">
              <div />
              <div />
              <div />
            </div>
          </>
        )}
        {results.isError && (
          <ErrorNotification error={results.error}>
            <button
              type="button"
              className="ui-button"
              disabled={results.isFetching}
              onClick={() => void results.refetch()}
            >
              Thử lại
            </button>
          </ErrorNotification>
        )}
        {results.data && <SearchResults vehicles={vehicles} criteria={key} />}
        {results.hasNextPage && (
          <button
            type="button"
            className="ui-button mt-4"
            disabled={results.isFetching}
            onClick={() => void results.fetchNextPage()}
          >
            {results.isFetchingNextPage ? "Đang tải thêm…" : "Xem thêm xe"}
          </button>
        )}
      </SearchForm>
      {criteriaError !== undefined && (
        <ErrorNotification error={criteriaError} />
      )}
      {query === null && <SearchGuide />}
    </div>
  );
}
