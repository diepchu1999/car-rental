import createClient from "openapi-fetch";
import { messageForErrorCode } from "./error-messages.js";
import type { paths } from "./generated/schema.js";

export class ApiClientError extends Error {
  constructor(
    readonly code: string,
    readonly status?: number,
    readonly requestId?: string,
  ) {
    super(messageForErrorCode(code));
    this.name = "ApiClientError";
  }
}

interface ApiClientOptions {
  clientVersion: string;
  getAccessToken: () => Promise<string | undefined>;
  origin?: string;
  fetch?: typeof globalThis.fetch;
}

/** Gọi backend cùng origin. Khi chạy dev, Vite chuyển tiếp các đường dẫn /api. */
export function createApiClient({
  clientVersion,
  getAccessToken,
  origin = globalThis.location.origin,
  fetch,
}: ApiClientOptions) {
  const apiOrigin = new URL(origin).origin;
  const client = createClient<paths>({
    baseUrl: apiOrigin,
    fetch,
    credentials: "omit",
    redirect: "error",
    headers: {
      "X-Client-Platform": "web",
      "X-Client-Version": clientVersion,
    },
  });
  client.use({
    async onRequest({ request, schemaPath }) {
      if (new URL(request.url).origin !== apiOrigin) {
        throw new ApiClientError("INTERNAL_ERROR");
      }
      request.headers.delete("Authorization");
      if (schemaPath.startsWith("/api/v1/public/")) return;

      const token = await getAccessToken();
      if (!token) throw new ApiClientError("UNAUTHENTICATED");
      request.headers.set("Authorization", `Bearer ${token}`);
    },
  });
  return client;
}

interface ApiResult<Data> {
  data?: { success: true; data: Data };
  error?: unknown;
  response: Response;
}

/** Dùng trong queryFn hoặc mutationFn để nhận data và báo lỗi theo cùng một cách. */
export async function apiData<Data>(
  request: Promise<ApiResult<Data>>,
): Promise<Data> {
  let result: ApiResult<Data>;
  try {
    result = await request;
  } catch (error) {
    if (error instanceof ApiClientError) throw error;
    if (error instanceof Error && error.name === "AbortError") throw error;
    throw new ApiClientError("INTERNAL_ERROR");
  }

  if (result.response.ok && result.data?.success === true) {
    return result.data.data;
  }

  const code =
    errorCode(result.error ?? result.data) ??
    (result.response.status === 401 ? "UNAUTHENTICATED" : "INTERNAL_ERROR");
  throw new ApiClientError(
    code,
    result.response.status,
    result.response.headers.get("X-Request-Id") ?? undefined,
  );
}

function errorCode(body: unknown): string | undefined {
  if (typeof body !== "object" || body === null || !("error" in body)) return;
  const error = body.error;
  if (typeof error !== "object" || error === null || !("code" in error)) return;
  return typeof error.code === "string" ? error.code : undefined;
}
