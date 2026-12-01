import { apiData } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { queryOptions } from "@tanstack/react-query";

export function currentAccountQuery(api: WebServices["api"]) {
  return queryOptions({
    queryKey: ["admin", "accounts", "me"],
    queryFn: ({ signal }) =>
      apiData(api.GET("/api/v1/admin/accounts/me", { signal })),
    retry: false,
  });
}
