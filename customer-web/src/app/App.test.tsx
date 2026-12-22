// @vitest-environment jsdom
import { createApiClient } from "@car-rental/web-shared";
import type { components } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  act,
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { StrictMode } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { App } from "./App";

const returnKey = "car-rental:customer-return-path";

function showApp(initialize: () => Promise<boolean>) {
  const privateAccount = {
    code: "TK-TEST01",
    phoneNumber: "+84912345678",
    roles: ["CUSTOMER"],
    branchCode: null,
    termsVersion: "local-test-v1",
    consentedAt: "2026-11-30T11:00:00Z",
  } satisfies components["schemas"]["CurrentAccountResponse"];

  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockImplementation(async (request) => {
      const path =
        request instanceof Request ? new URL(request.url).pathname : "";
      const data = path.endsWith("/documents")
        ? []
        : path.endsWith("/bank-account")
          ? {
              bankCode: "TEST",
              accountNumber: "0001122",
              accountHolder: "CUSTOMER",
            }
          : privateAccount;
      return Response.json({ success: true, data, error: null });
    });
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
  const view = render(
    <StrictMode>
      <QueryClientProvider client={queryClient}>
        <App services={{ auth, api }} />
      </QueryClientProvider>
    </StrictMode>,
  );
  return { auth, fetch, queryClient, unmount: view.unmount };
}

function open(path: string) {
  window.history.replaceState(null, "", path);
}

afterEach(() => {
  cleanup();
  window.sessionStorage.clear();
  window.localStorage.clear();
  open("/");
});

describe("Khung app khách", () => {
  it("mở trang tìm xe công khai và giữ bộ tìm kiếm trên URL", async () => {
    open("/?latitude=10.76&longitude=106.66&rentalType=DAILY");
    const { fetch } = showApp(async () => false);
    await screen.findByRole("heading", { level: 1, name: "Tìm xe tự lái" });
    expect(window.location.search).toBe(
      "?latitude=10.76&longitude=106.66&rentalType=DAILY",
    );
    expect(fetch).not.toHaveBeenCalled();
  });

  it("đưa khách chưa đăng nhập vào luồng OTP mà không gọi tài khoản trước", async () => {
    open("/tai-khoan");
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
    open("/tai-khoan");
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
    window.sessionStorage.setItem(returnKey, "/bao-gia?vehicle=XE-TEST01");
    const requestsBeforeSignOut = fetch.mock.calls.length;

    fireEvent.click(screen.getByRole("button", { name: "Đăng xuất" }));
    await screen.findByRole("button", { name: "Đăng nhập bằng số điện thoại" });
    await waitFor(() => expect(auth.logout).toHaveBeenCalledOnce());
    expect(screen.queryByText("TK-TEST01")).toBeNull();
    expect(
      queryClient.getQueryData(["customer", "accounts", "me"]),
    ).toBeUndefined();
    expect(window.sessionStorage.getItem(returnKey)).toBeNull();
    expect(fetch).toHaveBeenCalledTimes(requestsBeforeSignOut);
  });

  it("giữ callback cho Keycloak đọc trước khi React Router quay về đúng xe và bộ lọc", async () => {
    const destination =
      "/bao-gia?vehicle=XE-TEST01&latitude=10.76&longitude=106.66&rentalType=DAILY";
    open(destination);
    const earlier = showApp(async () => false);
    fireEvent.click(
      await screen.findByRole("button", {
        name: "Đăng nhập bằng số điện thoại",
      }),
    );
    await waitFor(() => expect(earlier.auth.login).toHaveBeenCalledOnce());
    expect(window.sessionStorage.getItem(returnKey)).toBe(destination);
    expect(window.sessionStorage.length).toBe(1);
    expect(window.localStorage.length).toBe(0);
    earlier.unmount();

    open("/auth/callback?code=test-only&state=pending");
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
    await screen.findByRole("heading", { name: "Báo giá" });
    expect(window.location.pathname + window.location.search).toBe(destination);
    expect(window.sessionStorage.getItem(returnKey)).toBeNull();
  });

  it("giữ đường dẫn sâu khi check-sso chuyển hướng lúc tải lại", async () => {
    const destination = "/don-cua-toi/DT-2611-TEST01";
    open(destination);
    const original = showApp(() => new Promise(() => {}));
    await waitFor(() =>
      expect(window.sessionStorage.getItem(returnKey)).toBe(destination),
    );
    original.unmount();

    open("/auth/callback?code=passive&state=pending");
    showApp(async () => true);
    await screen.findByRole("heading", { name: "Chi tiết đơn thuê" });
    expect(window.location.pathname).toBe(destination);
    expect(window.sessionStorage.getItem(returnKey)).toBeNull();
  });

  it.each([
    "https://outside.example/bao-gia",
    "//outside.example/bao-gia",
    "/\\outside.example/bao-gia",
    "/abc/..//outside.example/bao-gia",
    "/%2Foutside.example/bao-gia",
    "/auth/callback?code=test",
    "/auth/%63allback?code=test",
  ])("chặn đường quay về không hợp lệ %s", async (target) => {
    window.sessionStorage.setItem(returnKey, target);
    open("/auth/callback?code=test-only&state=pending");
    showApp(async () => true);
    await screen.findByRole("heading", { level: 1, name: "Tìm xe tự lái" });
    expect(window.location.pathname + window.location.search).toBe("/");
    expect(window.sessionStorage.getItem(returnKey)).toBeNull();
  });

  it("đóng menu điện thoại khi chuyển sang mục giấy tờ", async () => {
    showApp(async () => true);
    fireEvent.click(await screen.findByRole("button", { name: "Mở menu" }));
    const menu = await screen.findByRole("dialog", { name: "Điều hướng" });
    fireEvent.click(within(menu).getByRole("link", { name: "Giấy tờ" }));
    await screen.findByRole("heading", { name: "Giấy tờ" });
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(window.location.pathname).toBe("/giay-to");
    expect(
      within(screen.getByRole("navigation", { name: "Điều hướng chính" }))
        .getByRole("link", { name: "Giấy tờ" })
        .getAttribute("aria-current"),
    ).toBe("page");
  });

  it("giữ đúng mục hồ sơ và tách dữ liệu tài khoản, điều khoản, giấy tờ và ngân hàng", async () => {
    open("/tai-khoan");
    showApp(async () => true);
    const nav = within(
      await screen.findByRole("navigation", { name: "Hồ sơ khách thuê" }),
    );
    const account = within(
      await screen.findByRole("region", { name: "Thông tin tài khoản" }),
    );
    expect(account.getByText("TK-TEST01")).toBeTruthy();
    expect(account.getByText("Khách thuê")).toBeTruthy();
    const consent = within(
      screen.getByRole("region", { name: "Đồng ý điều khoản" }),
    );
    expect(consent.getByText("local-test-v1")).toBeTruthy();
    expect(consent.getByText("Đồng ý lúc")).toBeTruthy();
    const accountLink = nav.getByRole("link", { name: "Tài khoản của tôi" });
    expect(accountLink.getAttribute("aria-current")).toBe("page");
    const docs = nav.getByRole("link", { name: "Giấy tờ" });
    fireEvent.click(docs);
    await screen.findByRole("button", { name: "Nộp CCCD" });
    expect(docs.getAttribute("aria-current")).toBe("page");
    expect(accountLink.hasAttribute("aria-current")).toBe(false);
    expect(screen.queryByText("TK-TEST01")).toBeNull();
    const bank = nav.getByRole("link", { name: "Tài khoản ngân hàng" });
    fireEvent.click(bank);
    await screen.findByText("0001122");
    expect(bank.getAttribute("aria-current")).toBe("page");
    expect(document.title).toBe("Tài khoản ngân hàng | AresOto");
  });

  it.each(["/giay-to", "/tai-khoan-ngan-hang"])(
    "ẩn toàn bộ hồ sơ khi mở %s mà chưa đăng nhập",
    async (path) => {
      open(path);
      const { fetch, auth } = showApp(async () => false);
      await screen.findByRole("heading", { name: "Đăng nhập" });
      expect(
        screen.queryByRole("navigation", { name: "Hồ sơ khách thuê" }),
      ).toBeNull();
      expect(fetch).not.toHaveBeenCalled();
      expect(auth.login).not.toHaveBeenCalled();
    },
  );

  it("từ trang 404 về trang tìm xe mà không cần đăng nhập", async () => {
    open("/khong-ton-tai");
    const { fetch, auth } = showApp(async () => false);
    await screen.findByRole("heading", { name: "Không tìm thấy trang" });
    expect(screen.getByText("404")).toBeTruthy();
    fireEvent.click(screen.getByRole("link", { name: "Về trang tìm xe" }));
    await screen.findByRole("heading", { name: "Tìm xe tự lái", level: 1 });
    expect(window.location.pathname).toBe("/");
    expect(fetch).not.toHaveBeenCalled();
    expect(auth.login).not.toHaveBeenCalled();
  });

  it("hiện lỗi 401 tiếng Việt và cho phép đăng nhập lại", async () => {
    open("/tai-khoan");
    const { auth, fetch } = showApp(async () => true);
    fetch.mockImplementation(async () =>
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
