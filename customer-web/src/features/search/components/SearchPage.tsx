import { ErrorPanel } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { useInfiniteQuery } from "@tanstack/react-query";
import { useSearchParams } from "react-router";
import { searchVehicles } from "../api/search-vehicles";
import { readSearchQuery } from "../search-criteria";
import type { SearchBranch, SearchQuery, SearchVehicle } from "../types";
import { SearchForm } from "./SearchForm";
import { SearchResults } from "./SearchResults";

function parseCriteria(params: URLSearchParams) {
  let query: SearchQuery | null = null;
  let error: unknown;
  try {
    query = readSearchQuery(params);
  } catch (failure) {
    error = failure;
  }
  return { query, error };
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
  const { query, error: criteriaError } = parseCriteria(params);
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
      <h1 className="customer-title">Tìm xe</h1>
      <SearchForm
        key={key}
        initial={params}
        branches={[...branches.values()]}
        onSearch={submit}
      />
      {criteriaError !== undefined && <ErrorPanel error={criteriaError} />}
      {query !== null && (
        <section aria-labelledby="search-results-title" className="grid gap-4">
          <h2
            id="search-results-title"
            className="text-2xl font-bold tracking-tight"
          >
            Kết quả tìm xe
          </h2>
          {results.isPending && <p role="status">Đang tìm xe…</p>}
          {results.isError && <ErrorPanel error={results.error} />}
          {results.data && <SearchResults vehicles={vehicles} criteria={key} />}
          {results.hasNextPage && (
            <button
              type="button"
              className="customer-button justify-self-center"
              disabled={results.isFetching}
              onClick={() => void results.fetchNextPage()}
            >
              {results.isFetchingNextPage ? "Đang tải thêm…" : "Xem thêm xe"}
            </button>
          )}
        </section>
      )}
    </div>
  );
}
