import type { components, operations } from "@car-rental/web-shared";

export type SearchQuery =
  operations["PublicVehicleSearchController_search"]["parameters"]["query"];
export type SearchVehicle = components["schemas"]["SearchVehicleResponse"];
export type SearchBranch = components["schemas"]["SearchBranchResponse"];

export type SearchPosition = { latitude: number; longitude: number };

export const fuelLabels = {
  PETROL: "Xăng",
  DIESEL: "Dầu diesel",
  ELECTRIC: "Điện",
  HYBRID: "Hybrid",
} satisfies Record<NonNullable<SearchQuery["fuelType"]>, string>;

export const transmissionLabels = {
  MANUAL: "Số sàn",
  AUTOMATIC: "Số tự động",
} satisfies Record<NonNullable<SearchQuery["transmission"]>, string>;
