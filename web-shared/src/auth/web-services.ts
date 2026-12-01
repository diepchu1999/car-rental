import { createApiClient } from "../api/api-client.js";
import { createWebAuth } from "./web-auth.js";
import type { WebClientId } from "./web-auth.js";

interface WebServicesOptions {
  clientId: WebClientId;
  clientVersion: string;
  keycloakUrl: string;
  realm: string;
}

export function createWebServices({
  clientId,
  clientVersion,
  keycloakUrl,
  realm,
}: WebServicesOptions) {
  const origin = window.location.origin;
  const auth = createWebAuth({
    clientId,
    keycloakUrl,
    realm,
    callbackUrl: new URL("/auth/callback", origin).href,
    signedOutUrl: new URL("/", origin).href,
  });
  const api = createApiClient({
    origin,
    clientVersion,
    getAccessToken: auth.getAccessToken,
  });
  return { auth, api };
}

export type WebServices = ReturnType<typeof createWebServices>;
