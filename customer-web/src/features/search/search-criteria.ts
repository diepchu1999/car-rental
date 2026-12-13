import { ApiClientError } from "@car-rental/web-shared";
import { TZDate } from "react-day-picker";
import { fuelLabels, transmissionLabels } from "./types";
import type { SearchPosition, SearchQuery } from "./types";

export const vietnamTimeZone = "Asia/Ho_Chi_Minh";

export const seatOptions = ["4", "5", "7", "16"] as const;

function textParam(params: URLSearchParams, name: keyof SearchQuery) {
  const values = params.getAll(name);
  if (values.length > 1) throw new ApiClientError("INVALID_REQUEST");
  return values[0]?.trim() || undefined;
}

function numericParam(params: URLSearchParams, name: keyof SearchQuery) {
  const value = textParam(params, name);
  if (value === undefined) return undefined;
  const number = Number(value);
  if (!Number.isFinite(number)) throw new ApiClientError("INVALID_REQUEST");
  return number;
}

function enumParam<const Values extends readonly string[]>(
  params: URLSearchParams,
  name: keyof SearchQuery,
  allowed: Values,
): Values[number] | undefined {
  const value = textParam(params, name);
  if (value === undefined) return undefined;
  const matched = allowed.find((option) => option === value);
  if (matched === undefined) throw new ApiClientError("INVALID_REQUEST");
  return matched;
}

/** URL chia sẻ lưu giờ UTC và bộ lọc đã áp dụng; cursor chỉ dùng khi tải trang tiếp. */
export function readSearchQuery(params: URLSearchParams): SearchQuery | null {
  const startInclusive = textParam(params, "startInclusive");
  const endExclusive = textParam(params, "endExclusive");
  if (startInclusive === undefined || endExclusive === undefined) return null;
  const latitude = numericParam(params, "latitude");
  const longitude = numericParam(params, "longitude");
  const rentalType = enumParam(params, "rentalType", [
    "HOURLY",
    "DAILY",
    "MONTHLY",
  ]);
  const driveMode = enumParam(params, "driveMode", [
    "SELF_DRIVE",
    "WITH_DRIVER",
  ]);
  if (
    latitude === undefined ||
    longitude === undefined ||
    rentalType === undefined ||
    driveMode === undefined
  ) {
    throw new ApiClientError("INVALID_REQUEST");
  }

  const free = enumParam(params, "collateralFree", ["false", "true"]);
  return {
    latitude,
    longitude,
    startInclusive,
    endExclusive,
    rentalType,
    driveMode,
    pickupMethod: enumParam(params, "pickupMethod", ["BRANCH", "DELIVERY"]),
    radiusKm: numericParam(params, "radiusKm"),
    seats: enumParam(params, "seats", seatOptions),
    transmission: enumParam(
      params,
      "transmission",
      Object.keys(transmissionLabels) as (keyof typeof transmissionLabels)[],
    ),
    fuelType: enumParam(
      params,
      "fuelType",
      Object.keys(fuelLabels) as (keyof typeof fuelLabels)[],
    ),
    make: textParam(params, "make"),
    model: textParam(params, "model"),
    collateralFree: free === undefined ? undefined : free === "true",
    minRentalAmount: numericParam(params, "minRentalAmount"),
    maxRentalAmount: numericParam(params, "maxRentalAmount"),
    sort: enumParam(params, "sort", ["NEAREST", "PRICE_ASC", "RATING_DESC"]),
  };
}

export function readMapPosition(
  params: URLSearchParams,
): SearchPosition | null {
  try {
    const latitude = numericParam(params, "latitude");
    const longitude = numericParam(params, "longitude");
    if (
      latitude === undefined ||
      longitude === undefined ||
      Math.abs(latitude) > 90 ||
      Math.abs(longitude) > 180
    )
      return null;
    return { latitude, longitude };
  } catch {
    return null;
  }
}

export function readVietnamDate(iso: string | null) {
  const timestamp = iso === null ? NaN : Date.parse(iso);
  return Number.isFinite(timestamp)
    ? new TZDate(timestamp, vietnamTimeZone)
    : undefined;
}

export function vietnamTime(date: Date | undefined) {
  if (!date) return "";
  return [date.getHours(), date.getMinutes()]
    .map((part) => String(part).padStart(2, "0"))
    .join(":");
}

/** Nhãn ngắn của một ngày đã được đọc theo múi giờ Việt Nam. */
export function vietnamDateLabel(date: Date) {
  const weekDay = date.getDay();
  const weekday = weekDay === 0 ? "CN" : `T${weekDay + 1}`;
  const day = String(date.getDate()).padStart(2, "0");
  const month = String(date.getMonth() + 1).padStart(2, "0");
  return `${weekday} ${day}/${month}`;
}

/** Lấy các thành phần ngày theo lịch Việt Nam rồi gửi thời điểm UTC cho server. */
export function vietnamDateTimeToIso(date: Date, time: string) {
  const [hours, minutes] = time.split(":").map(Number);
  if (hours === undefined || minutes === undefined) {
    throw new Error("A local time requires hours and minutes.");
  }
  const local = new TZDate(
    date.getFullYear(),
    date.getMonth(),
    date.getDate(),
    hours,
    minutes,
    vietnamTimeZone,
  );
  return new Date(local.getTime()).toISOString();
}
