import { apiData } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import type { SearchQuery } from "../types";

export function searchVehicles(
  api: WebServices["api"],
  query: SearchQuery,
  signal: AbortSignal,
) {
  return apiData(
    api.GET("/api/v1/public/vehicles", {
      params: { query },
      signal,
    }),
  );
}
