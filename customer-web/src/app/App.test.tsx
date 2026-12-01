// @vitest-environment jsdom
import { createApiClient } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  act,
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { App } from "./App";

function showApp(initialize: () => Promise<boolean>) {
  const privateAccount = {
    code: "TK-TEST01",
    phoneNumber: "+84912345678",
    roles: ["CUSTOMER"],
    branchCode: null,
    termsVersion: "local-test-v1",
    consentedAt: "2026-11-30T11:00:00Z",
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
    getAccessToken: vi.fn(async () => "test-customer"),
  };
  const api = createApiClient({
    clientVersion: "0.0.1",
    getAccessToken: auth.getAccessToken,
    origin: "http://localhost:5173",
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

afterEach(() => {
  cleanup();
  window.history.replaceState(null, "", "/");
});

describe("Khung app khách", () => {
  it("đưa khách chưa đăng nhập vào luồng OTP mà không gọi tài khoản trước", async () => {
    const { auth, fetch } = showApp(async () => false);
    fireEvent.click(
      await screen.findByRole("button", {
        name: "Đăng nhập bằng số điện thoại",
      }),
    );
    expect(auth.login).toHaveBeenCalledOnce();
    expect(fetch).not.toHaveBeenCalled();
  });

  it("đọc endpoint tài khoản khách, bỏ tài khoản khỏi giao diện và cache khi đăng xuất", async () => {
    const { auth, fetch, queryClient } = showApp(async () => true);
    await screen.findByText("TK-TEST01");
    expect(screen.getByText("local-test-v1")).toBeTruthy();
    const request = fetch.mock.calls[0]?.[0];
    expect(request).toBeInstanceOf(Request);
    if (!(request instanceof Request))
      throw new Error("Expected a customer account request");
    expect(new URL(request.url).pathname).toBe("/api/v1/client/accounts/me");
    expect(request.headers.get("Authorization")).toBe("Bearer test-customer");
    expect(
      queryClient.getQueryData(["customer", "accounts", "me"]),
    ).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "Đăng xuất" }));
    await screen.findByRole("button", { name: "Đăng nhập bằng số điện thoại" });
    await waitFor(() => expect(auth.logout).toHaveBeenCalledOnce());
    expect(screen.queryByText("TK-TEST01")).toBeNull();
    expect(
      queryClient.getQueryData(["customer", "accounts", "me"]),
    ).toBeUndefined();
    expect(fetch).toHaveBeenCalledOnce();
  });

  it("giữ callback cho Keycloak đọc trước khi React Router chuyển về trang tài khoản", async () => {
    window.history.replaceState(
      null,
      "",
      "/auth/callback?code=test-only&state=pending",
    );
    let finish!: (authenticated: boolean) => void;
    const pending = new Promise<boolean>((resolve) => {
      finish = resolve;
    });
    const { fetch } = showApp(() => pending);
    expect(window.location.search).toBe("?code=test-only&state=pending");
    expect(fetch).not.toHaveBeenCalled();
    expect(screen.getByRole("status").textContent).toContain(
      "Đang kiểm tra phiên",
    );

    await act(async () => finish(true));
    await screen.findByText("TK-TEST01");
    expect(window.location.pathname).toBe("/");
    expect(window.location.search).toBe("");
  });

  it("hiện lỗi 401 tiếng Việt và cho phép đăng nhập lại", async () => {
    const { auth, fetch } = showApp(async () => true);
    fetch.mockResolvedValueOnce(
      Response.json(
        {
          success: false,
          data: null,
          error: { code: "UNAUTHENTICATED" },
        },
        { status: 401, headers: { "X-Request-Id": "test-401" } },
      ),
    );
    const alert = await screen.findByRole("alert");
    expect(alert.textContent).toContain("Vui lòng đăng nhập để tiếp tục.");
    expect(alert.textContent).toContain("test-401");
    fireEvent.click(screen.getByRole("button", { name: "Đăng nhập lại" }));
    await screen.findByRole("button", { name: "Đăng nhập bằng số điện thoại" });
    expect(auth.login).toHaveBeenCalledOnce();
  });
});
