import react from "@vitejs/plugin-react";
import { fileURLToPath } from "node:url";
import { defineConfig, loadEnv } from "vite";
import type { UserConfig } from "vite";

const repository = fileURLToPath(new URL("../../", import.meta.url));

/** Chỉ đưa địa chỉ Keycloak và realm sang trình duyệt. Cổng backend chỉ dùng ở máy dev. */
export function webViteConfig(
  port: number,
  version: string,
  build?: UserConfig["build"],
) {
  return defineConfig(({ mode }) => {
    const env = loadEnv(mode, repository, [
      "CAR_RENTAL_API_PORT",
      "CAR_RENTAL_KEYCLOAK_BASE_URL",
      "CAR_RENTAL_KEYCLOAK_REALM",
    ]);
    return {
      plugins: [react()],
      build,
      define: {
        "import.meta.env.VITE_APP_VERSION": JSON.stringify(version),
        "import.meta.env.VITE_KEYCLOAK_URL": JSON.stringify(
          env.CAR_RENTAL_KEYCLOAK_BASE_URL ?? "http://localhost:8080",
        ),
        "import.meta.env.VITE_KEYCLOAK_REALM": JSON.stringify(
          env.CAR_RENTAL_KEYCLOAK_REALM ?? "car-rental",
        ),
      },
      server: {
        host: "localhost",
        port,
        strictPort: true,
        proxy: {
          "/api": `http://127.0.0.1:${env.CAR_RENTAL_API_PORT ?? "8081"}`,
        },
      },
    };
  });
}
