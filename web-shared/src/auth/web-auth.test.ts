import { beforeEach, describe, expect, it, vi } from "vitest";
import Keycloak from "keycloak-js";
import { acceptsWebIdentity, createWebAuth } from "./web-auth.js";
import type { WebClientId } from "./web-auth.js";

const adapter = vi.hoisted(() => ({
  init: vi.fn<() => Promise<boolean>>(),
  updateToken: vi.fn<() => Promise<boolean>>(),
  login: vi.fn<() => Promise<void>>(),
  logout: vi.fn<() => Promise<void>>(),
  clearToken: vi.fn(),
  authenticated: true,
  token: "memory-only-token",
  tokenParsed: { azp: "customer-web" },
  realmAccess: { roles: ["CUSTOMER"] },
}));

vi.mock("keycloak-js", () => ({
  default: vi.fn(function () {
    return adapter;
  }),
}));

function create(clientId: WebClientId = "customer-web") {
  const origin =
    clientId === "customer-web"
      ? "http://localhost:5173"
      : "http://localhost:5174";
  return createWebAuth({
    clientId,
    keycloakUrl: "http://localhost:8080",
    realm: "car-rental",
    callbackUrl: `${origin}/auth/callback`,
    signedOutUrl: `${origin}/`,
  });
}

describe("Đăng nhập dùng chung", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    adapter.init.mockResolvedValue(true);
    adapter.updateToken.mockResolvedValue(false);
    adapter.login.mockResolvedValue(undefined);
    adapter.logout.mockResolvedValue(undefined);
    adapter.authenticated = true;
    adapter.token = "memory-only-token";
    adapter.tokenParsed.azp = "customer-web";
    adapter.realmAccess.roles = ["CUSTOMER"];
    adapter.clearToken.mockImplementation(() => {
      adapter.authenticated = false;
      adapter.token = "";
    });
  });

  it("khởi tạo Keycloak đúng client và một lần với Code + PKCE S256", async () => {
    const auth = create();
    await expect(
      Promise.all([auth.initialize(), auth.initialize()]),
    ).resolves.toEqual([true, true]);
    expect(Keycloak).toHaveBeenCalledWith({
      url: "http://localhost:8080",
      realm: "car-rental",
      clientId: "customer-web",
    });
    expect(adapter.init).toHaveBeenCalledOnce();
    expect(adapter.init).toHaveBeenCalledWith({
      onLoad: "check-sso",
      redirectUri: "http://localhost:5173/auth/callback",
      responseMode: "query",
      flow: "standard",
      pkceMethod: "S256",
    });
  });

  it("giữ trạng thái khách chưa đăng nhập khi Keycloak không có phiên", async () => {
    adapter.init.mockResolvedValue(false);
    adapter.authenticated = false;
    const auth = create();
    await expect(auth.initialize()).resolves.toBe(false);
    await expect(auth.getAccessToken()).resolves.toBeUndefined();
    expect(adapter.updateToken).not.toHaveBeenCalled();
  });

  it("chỉ nhận cặp client và vai hợp lệ, vai lạ hoặc vai đối tác không cấp quyền", () => {
    expect(
      acceptsWebIdentity("admin-web", "customer-web", ["CUSTOMER", "ADMIN"]),
    ).toBe(false);
    expect(
      acceptsWebIdentity("customer-web", "admin-web", ["CUSTOMER", "ADMIN"]),
    ).toBe(false);
    expect(
      acceptsWebIdentity("admin-web", "admin-web", [
        "CUSTOMER",
        "FUTURE_ROLE",
        "HOST",
      ]),
    ).toBe(false);
    expect(
      acceptsWebIdentity("admin-web", "admin-web", ["DOCUMENT_VERIFIER"]),
    ).toBe(true);
    expect(
      acceptsWebIdentity("customer-web", "customer-web", [
        "CUSTOMER",
        "FUTURE_ROLE",
      ]),
    ).toBe(true);
  });

  it("xoá token và báo ACCESS_DENIED khi đăng nhập sai app hoặc vai", async () => {
    const auth = create("admin-web");
    await expect(auth.initialize()).rejects.toMatchObject({
      code: "ACCESS_DENIED",
    });
    expect(adapter.clearToken).toHaveBeenCalledOnce();
    await expect(auth.getAccessToken()).resolves.toBeUndefined();
  });

  it("chuyển lỗi access_denied từ OIDC sang thông báo tiếng Việt", async () => {
    adapter.init.mockRejectedValue({ error: "access_denied" });
    await expect(create("admin-web").initialize()).rejects.toMatchObject({
      code: "ACCESS_DENIED",
    });
  });

  it("lấy token sau refresh, xoá phiên khi Keycloak từ chối refresh", async () => {
    const auth = create();
    adapter.updateToken
      .mockImplementationOnce(async () => {
        adapter.token = "refreshed-memory-token";
        return true;
      })
      .mockRejectedValueOnce(new Error("refresh rejected"));
    await expect(auth.getAccessToken()).resolves.toBe("refreshed-memory-token");
    expect(adapter.updateToken).toHaveBeenCalledWith(30);
    await expect(auth.getAccessToken()).rejects.toMatchObject({
      code: "UNAUTHENTICATED",
    });
    await expect(auth.getAccessToken()).resolves.toBeUndefined();
  });

  it("đăng nhập và đăng xuất qua đúng URI của app", async () => {
    const auth = create("admin-web");
    await auth.login();
    expect(adapter.login).toHaveBeenCalledWith({
      redirectUri: "http://localhost:5174/auth/callback",
    });
    await auth.logout();
    expect(adapter.logout).toHaveBeenCalledWith({
      redirectUri: "http://localhost:5174/",
    });
    expect(adapter.clearToken).toHaveBeenCalledOnce();
    await expect(auth.getAccessToken()).resolves.toBeUndefined();
  });

  it("không đưa token ra nếu refresh trả về sau khi đã bắt đầu đăng xuất", async () => {
    const auth = create();
    let finishRefresh!: (value: boolean) => void;
    const refresh = new Promise<boolean>((resolve) => {
      finishRefresh = resolve;
    });
    adapter.updateToken.mockReturnValueOnce(refresh);
    const pendingToken = auth.getAccessToken();
    await auth.logout();
    adapter.token = "late-refresh-token";
    finishRefresh(true);
    await expect(pendingToken).resolves.toBeUndefined();
    expect(adapter.token).toBe("");
  });
});
