import { ApiClientError, apiData } from "@car-rental/web-shared";
import type { components, WebServices } from "@car-rental/web-shared";

type Api = WebServices["api"];
type Schemas = components["schemas"];
export type Quote = Schemas["QuoteResponse"];
export type QuoteInput = Schemas["CreateQuoteRequest"];
export type Booking = Schemas["BookingResponse"];
export type BookingListItem = Schemas["BookingListItemResponse"];
export type DepositTransfer = Schemas["DepositTransferResponse"];
export const bookingListKey = ["customer", "bookings"];

export function bookingDetailKey(code: string) {
  return ["customer", "booking", code];
}

export async function createQuote(
  api: Api,
  body: QuoteInput,
  signal?: AbortSignal,
) {
  const quote = await apiData(
    api.POST("/api/v1/client/quotes", { body, signal }),
  );
  if (!quote.code) throw new ApiClientError("INTERNAL_ERROR");
  return quote.code;
}

export function readQuote(api: Api, code: string, signal: AbortSignal) {
  return apiData(
    api.GET("/api/v1/client/quotes/{code}", {
      params: { path: { code } },
      signal,
    }),
  );
}

export async function createBooking(
  api: Api,
  quoteCode: string,
  key: string,
  signal: AbortSignal,
) {
  const booking = await apiData(
    api.POST("/api/v1/client/bookings", {
      body: { quoteCode },
      params: { header: { "Idempotency-Key": key } },
      signal,
    }),
  );
  if (!booking.code) throw new ApiClientError("INTERNAL_ERROR");
  return booking.code;
}

/** BR-131: đơn đang chờ trả cọc, nếu có, là đơn mới nhất. */
export async function findPendingBooking(api: Api, signal: AbortSignal) {
  const page = await listBookings(api, { limit: 1 }, signal);
  return (
    page.items.find((booking) => booking.status === "PENDING_PAYMENT")?.code ??
    null
  );
}

/** Truyền nguyên cursor do backend cấp cho chính tài khoản đang đăng nhập. */
export function listBookings(
  api: Api,
  query: { cursor?: string; limit?: number },
  signal: AbortSignal,
) {
  return apiData(
    api.GET("/api/v1/client/bookings", {
      params: { query },
      signal,
    }),
  );
}

export function readBooking(api: Api, code: string, signal: AbortSignal) {
  return apiData(
    api.GET("/api/v1/client/bookings/{code}", {
      params: { path: { code } },
      signal,
    }),
  );
}

/** BR-238: báo đã chuyển cọc, backend quyết hạn mới và điều kiện ngân hàng. */
export function declareBookingDeposit(
  api: Api,
  code: string,
  signal: AbortSignal,
) {
  return apiData(
    api.POST("/api/v1/client/bookings/{code}/deposit-declarations", {
      params: { path: { code } },
      signal,
    }),
  );
}

/** BR-301/304: yêu cầu huỷ đơn chờ; backend xử lý khoản phải hoàn và nhả lịch. */
export function cancelBooking(api: Api, code: string, signal: AbortSignal) {
  return apiData(
    api.POST("/api/v1/client/bookings/{code}/cancel", {
      params: { path: { code } },
      signal,
    }),
  );
}
