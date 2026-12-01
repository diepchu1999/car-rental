import Keycloak from "keycloak-js";
import { ApiClientError } from "../api/api-client.js";

export type WebClientId = "customer-web" | "admin-web";

interface WebAuthOptions {
  keycloakUrl: string;
  realm: string;
  clientId: WebClientId;
  callbackUrl: string;
  signedOutUrl: string;
}

const employeeRoles = new Set([
  "BRANCH_STAFF",
  "BRANCH_MANAGER",
  "DELIVERY_STAFF",
  "DRIVER",
  "ACCOUNTANT",
  "OPERATIONS_MANAGER",
  "ADMIN",
  "DOCUMENT_VERIFIER",
]);

/** Kiểm app và vai để hiển thị đúng màn hình. Backend vẫn quyết định quyền của từng API. */
export function acceptsWebIdentity(
  clientId: WebClientId,
  authorizedParty: unknown,
  roles: readonly string[],
): boolean {
  if (authorizedParty !== clientId) return false;
  return clientId === "customer-web"
    ? roles.includes("CUSTOMER")
    : roles.some((role) => employeeRoles.has(role));
}

/** BR-120/129/809: dùng luồng của từng client Keycloak và chỉ giữ token trong bộ nhớ. */
export function createWebAuth({
  keycloakUrl,
  realm,
  clientId,
  callbackUrl,
  signedOutUrl,
}: WebAuthOptions) {
  const adapter = new Keycloak({ url: keycloakUrl, realm, clientId });
  let initialization: Promise<boolean> | undefined;
  let signingOut = false;

  async function requireAppToken() {
    if (
      !acceptsWebIdentity(
        clientId,
        adapter.tokenParsed?.azp,
        adapter.realmAccess?.roles ?? [],
      )
    ) {
      await adapter.clearToken();
      throw new ApiClientError("ACCESS_DENIED");
    }
    if (!adapter.token) throw new ApiClientError("UNAUTHENTICATED");
    return adapter.token;
  }

  async function initialize() {
    let authenticated: boolean;
    try {
      authenticated = await adapter.init({
        onLoad: "check-sso",
        redirectUri: callbackUrl,
        responseMode: "query",
        flow: "standard",
        pkceMethod: "S256",
      });
    } catch (error) {
      if (isAccessDenied(error)) throw new ApiClientError("ACCESS_DENIED");
      throw new ApiClientError("INTERNAL_ERROR");
    }
    if (signingOut) {
      await adapter.clearToken();
      return false;
    }
    if (authenticated) await requireAppToken();
    return authenticated;
  }

  return {
    initialize() {
      initialization ??= initialize();
      return initialization;
    },
    async login() {
      try {
        await adapter.login({ redirectUri: callbackUrl });
      } catch {
        throw new ApiClientError("INTERNAL_ERROR");
      }
    },
    async getAccessToken() {
      if (signingOut || !adapter.authenticated) return;
      try {
        // Thư viện gộp các yêu cầu refresh đồng thời dùng cùng một phiên.
        await adapter.updateToken(30);
      } catch {
        await adapter.clearToken();
        throw new ApiClientError("UNAUTHENTICATED");
      }
      if (signingOut) {
        await adapter.clearToken();
        return;
      }
      return requireAppToken();
    },
    async logout() {
      signingOut = true;
      try {
        await adapter.logout({ redirectUri: signedOutUrl });
      } catch {
        throw new ApiClientError("INTERNAL_ERROR");
      } finally {
        await adapter.clearToken();
      }
    },
  };
}

function isAccessDenied(value: unknown): boolean {
  return (
    typeof value === "object" &&
    value !== null &&
    "error" in value &&
    value.error === "access_denied"
  );
}
