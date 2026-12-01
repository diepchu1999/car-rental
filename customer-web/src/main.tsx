import { createWebServices } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { App } from "./app/App";
import "@fontsource-variable/inter";
import "@car-rental/web-shared/portal.css";
import "./app/styles.css";

const services = createWebServices({
  clientId: "customer-web",
  clientVersion: import.meta.env.VITE_APP_VERSION,
  keycloakUrl: import.meta.env.VITE_KEYCLOAK_URL,
  realm: import.meta.env.VITE_KEYCLOAK_REALM,
});
const queryClient = new QueryClient();
const root = document.getElementById("root");
if (!root) throw new Error("Missing app container");

createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <App services={services} />
    </QueryClientProvider>
  </StrictMode>,
);
