import { describe, expect, it, vi } from "vitest";
import { apiData, createApiClient } from "./api-client.js";
import { messageForErrorCode } from "./error-messages.js";
import type { components } from "./generated/schema.js";

const origin = "http://localhost:5173";
const account: components["schemas"]["CurrentAccountResponse"] = {
  code: "TK-ABC123",
  phoneNumber: "+84912345678",
  roles: ["CUSTOMER"],
  branchCode: null,
  termsVersion: "local-test-v1",
  consentedAt: "2026-11-30T01:00:00Z",
};

function setup(
  fetch: typeof globalThis.fetch,
  getAccessToken = vi
    .fn<() => Promise<string | undefined>>()
    .mockResolvedValue("test-token"),
) {
  return {
    client: createApiClient({
      origin,
      clientVersion: "0.0.1",
      fetch,
      getAccessToken,
    }),
    getAccessToken,
  };
}

describe("HTTP client dùng chung", () => {
  it("đợi token đã làm mới và trả payload có kiểu của tài khoản", async () => {
    const fetch = vi.fn(async (request) => {
      expect(request.url).toBe(`${origin}/api/v1/client/accounts/me`);
      expect(request.headers.get("Authorization")).toBe(
        "Bearer refreshed-token",
      );
      expect(request.headers.get("X-Client-Platform")).toBe("web");
      expect(request.headers.get("X-Client-Version")).toBe("0.0.1");
      expect(request.credentials).toBe("omit");
      return Response.json({ success: true, data: account, error: null });
    });
    const { client, getAccessToken } = setup(fetch);
    getAccessToken.mockResolvedValue("refreshed-token");
    await expect(
      apiData(client.GET("/api/v1/client/accounts/me")),
    ).resolves.toEqual(account);
    expect(getAccessToken).toHaveBeenCalledOnce();
  });

  it("gọi tìm xe công khai mà không lấy hoặc gửi bearer", async () => {
    const fetch = vi.fn(async (request) => {
      expect(request.headers.get("Authorization")).toBeNull();
      return Response.json({
        success: true,
        data: { items: [], nextCursor: null },
        error: null,
      });
    });
    const { client, getAccessToken } = setup(fetch);
    const page = await apiData(
      client.GET("/api/v1/public/vehicles", {
        headers: { Authorization: "Bearer unexpected" },
        params: {
          query: {
            latitude: 10.76,
            longitude: 106.66,
            startInclusive: "2026-12-01T03:00:00Z",
            endExclusive: "2026-12-01T09:00:00Z",
            rentalType: "DAILY",
            driveMode: "SELF_DRIVE",
          },
        },
      }),
    );
    expect(page.items).toEqual([]);
    expect(getAccessToken).not.toHaveBeenCalled();
  });

  it("chặn gọi API riêng tư khi thiếu token", async () => {
    const fetch = vi.fn();
    const { client, getAccessToken } = setup(fetch);
    getAccessToken.mockResolvedValue(undefined);
    await expect(
      apiData(client.GET("/api/v1/admin/accounts/me")),
    ).rejects.toMatchObject({ code: "UNAUTHENTICATED" });
    expect(fetch).not.toHaveBeenCalled();
  });

  it("chặn đích khác origin trước khi lấy bearer", async () => {
    const fetch = vi.fn();
    const { client, getAccessToken } = setup(fetch);
    await expect(
      apiData(
        client.GET("/api/v1/admin/accounts/me", {
          baseUrl: "https://example.invalid",
        }),
      ),
    ).rejects.toMatchObject({ code: "INTERNAL_ERROR" });
    expect(getAccessToken).not.toHaveBeenCalled();
    expect(fetch).not.toHaveBeenCalled();
  });

  it("giữ mã lỗi, HTTP status và request ID, dùng thông báo tiếng Việt cho 409", async () => {
    const fetch = vi.fn(async () =>
      Response.json(
        {
          success: false,
          data: null,
          error: { code: "VEHICLE_NOT_AVAILABLE", message: "server message" },
        },
        { status: 409, headers: { "X-Request-Id": "test-request-1" } },
      ),
    );
    const { client } = setup(fetch);
    await expect(
      apiData(
        client.POST("/api/v1/client/bookings", {
          body: { quoteCode: "BG-2611-ABC123" },
          params: { header: { "Idempotency-Key": "test-key" } },
        }),
      ),
    ).rejects.toMatchObject({
      status: 409,
      code: "VEHICLE_NOT_AVAILABLE",
      requestId: "test-request-1",
      message: messageForErrorCode("VEHICLE_NOT_AVAILABLE"),
    });
    expect(fetch).toHaveBeenCalledOnce();
  });

  it("xử lý được mã lỗi backend mới hơn bản frontend", async () => {
    const { client } = setup(
      vi.fn(async () =>
        Response.json(
          {
            success: false,
            error: { code: "FUTURE_ERROR", message: "mô tả từ server" },
          },
          { status: 422 },
        ),
      ),
    );
    await expect(
      apiData(client.GET("/api/v1/client/accounts/me")),
    ).rejects.toMatchObject({
      code: "FUTURE_ERROR",
      message: messageForErrorCode("INTERNAL_ERROR"),
    });
  });

  it("chuyển lỗi mạng và phản hồi không phải JSON thành lỗi tiếng Việt", async () => {
    const unreachable = setup(
      vi.fn().mockRejectedValue(new TypeError("network error")),
    );
    const badGateway = setup(
      vi.fn(async () => new Response("<html>", { status: 502 })),
    );
    for (const { client } of [unreachable, badGateway]) {
      await expect(
        apiData(client.GET("/api/v1/client/accounts/me")),
      ).rejects.toMatchObject({
        code: "INTERNAL_ERROR",
        message: messageForErrorCode("INTERNAL_ERROR"),
      });
    }
  });

  it("giữ trạng thái huỷ để TanStack Query xử lý tín hiệu AbortSignal", async () => {
    const cancelled = new DOMException("cancelled", "AbortError");
    const { client } = setup(vi.fn().mockRejectedValue(cancelled));
    await expect(
      apiData(client.GET("/api/v1/client/accounts/me")),
    ).rejects.toBe(cancelled);
  });
});
