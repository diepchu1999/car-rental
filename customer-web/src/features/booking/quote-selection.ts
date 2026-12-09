import type { Quote, QuoteInput } from "./api/customer-bookings";

function quoteInput(selection: Partial<QuoteInput>): QuoteInput | null {
  const { vehicleCode, startAt, endAt, driveMode, rentalType, pickupMethod } =
    selection;
  if (
    !vehicleCode ||
    !startAt ||
    !endAt ||
    !Number.isFinite(Date.parse(startAt)) ||
    !Number.isFinite(Date.parse(endAt)) ||
    !driveMode ||
    !rentalType ||
    !pickupMethod
  ) {
    return null;
  }
  return { vehicleCode, startAt, endAt, driveMode, rentalType, pickupMethod };
}

/** Chỉ gửi các trường của báo giá, giữ nguyên giờ từ URL tìm xe. */
export function readQuoteSelection(search: string): QuoteInput | null {
  const params = new URLSearchParams(search);
  const [driveMode, rentalType, pickupMethod] = [
    params.get("driveMode"),
    params.get("rentalType"),
    params.get("pickupMethod") ?? "BRANCH",
  ];
  if (
    (driveMode !== "SELF_DRIVE" && driveMode !== "WITH_DRIVER") ||
    (rentalType !== "HOURLY" &&
      rentalType !== "DAILY" &&
      rentalType !== "MONTHLY") ||
    (pickupMethod !== "BRANCH" && pickupMethod !== "DELIVERY")
  ) {
    return null;
  }
  return quoteInput({
    vehicleCode: params.get("vehicle") ?? undefined,
    startAt: params.get("startInclusive") ?? undefined,
    endAt: params.get("endExclusive") ?? undefined,
    driveMode,
    rentalType,
    pickupMethod,
  });
}

/** Tạo lại báo giá từ lựa chọn server đã lưu, kể cả khi mở bằng mã báo giá. */
export function repeatQuoteSelection(quote: Quote) {
  return quoteInput(quote);
}

export function searchReturnPath(search: string) {
  const params = new URLSearchParams(search);
  params.delete("vehicle");
  const query = params.toString();
  return query ? `/?${query}` : "/";
}
