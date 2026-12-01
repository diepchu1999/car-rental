// @vitest-environment jsdom
import { ApiClientError, createApiClient } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "./App";

beforeEach(() => {
  vi.stubGlobal("matchMedia", (query: string): MediaQueryList => ({
    media: query,
    matches: false,
    onchange: null,
    addListener() {},
    removeListener() {},
    addEventListener() {},
    removeEventListener() {},
    dispatchEvent() {
      return true;
    },
  }));
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  window.history.replaceState(null, "", "/");
});

function showApp(initialize: () => Promise<boolean>) {
  const privateAccount = {
    code: "TK-STAFF1",
    phoneNumber: "+84912340111",
    roles: ["ACCOUNTANT", "FUTURE_ROLE"],
    branchCode: "CN-AB12CD",
    termsVersion: null,
    consentedAt: null,
  };
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockImplementation(async () =>
      Response.json({ success: true, data: privateAccount, error: null }),
    );
  const auth = {
    initialize,
    login: vi.fn(async () => {}),
    logout: vi.fn(async () => {}),
    getAccessToken: vi.fn(async () => "test-employee"),
  };
  const api = createApiClient({
    clientVersion: "0.0.1",
    getAccessToken: auth.getAccessToken,
    origin: "http://localhost:5174",
    fetch,
  });
  const queryClient = new QueryClient();
  render(
    <QueryClientProvider client={queryClient}>
      <App services={{ auth, api }} />
    </QueryClientProvider>,
  );
  return { auth, fetch, queryClient };
}

describe("Khung app nhân viên", () => {
  it("hiện lời nhắc đăng nhập bằng tài khoản nhân viên khi chưa có phiên", async () => {
    const { auth, fetch } = showApp(async () => false);
    expect(
      await screen.findByRole("heading", { name: "Đăng nhập nhân viên" }),
    ).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Đăng nhập" }));
    expect(auth.login).toHaveBeenCalledOnce();
    expect(fetch).not.toHaveBeenCalled();
  });

  it("hiện từ chối tiếng Việt khi sai app hoặc vai và không gọi API admin", async () => {
    const { fetch } = showApp(async () => {
      throw new ApiClientError("ACCESS_DENIED");
    });
    const alert = await screen.findByRole("alert");
    expect(alert.textContent).toContain(
      "Tài khoản của bạn không có quyền thực hiện thao tác này.",
    );
    expect(fetch).not.toHaveBeenCalled();
  });

  it("đọc endpoint admin và hiển thị cả khi gặp vai mới, rồi xoá cache khi đăng xuất", async () => {
    const { auth, fetch, queryClient } = showApp(async () => true);
    await screen.findByText("TK-STAFF1");
    expect(screen.getByText("CN-AB12CD")).toBeTruthy();
    expect(screen.getByText("Kế toán, Vai trò mới")).toBeTruthy();
    const request = fetch.mock.calls[0]?.[0];
    expect(request).toBeInstanceOf(Request);
    if (!(request instanceof Request))
      throw new Error("Expected an admin account request");
    expect(new URL(request.url).pathname).toBe("/api/v1/admin/accounts/me");
    expect(request.headers.get("Authorization")).toBe("Bearer test-employee");

    fireEvent.click(screen.getByRole("button", { name: "Đăng xuất" }));
    await screen.findByRole("heading", { name: "Đăng nhập nhân viên" });
    await waitFor(() => expect(auth.logout).toHaveBeenCalledOnce());
    expect(screen.queryByText("TK-STAFF1")).toBeNull();
    expect(
      queryClient.getQueryData(["admin", "accounts", "me"]),
    ).toBeUndefined();
    expect(fetch).toHaveBeenCalledOnce();
  });

  it("dùng màn lỗi chung khi backend lỗi và tải lại tài khoản qua nút Thử lại", async () => {
    const { fetch } = showApp(async () => true);
    fetch.mockResolvedValueOnce(
      Response.json(
        {
          success: false,
          data: null,
          error: { code: "INTERNAL_ERROR", message: "backend details" },
        },
        { status: 500 },
      ),
    );
    expect((await screen.findByRole("alert")).textContent).toContain(
      "Hệ thống gặp lỗi. Vui lòng thử lại sau.",
    );
    fireEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    await screen.findByText("TK-STAFF1");
    expect(fetch).toHaveBeenCalledTimes(2);
  });
});
