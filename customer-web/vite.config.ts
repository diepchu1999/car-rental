import tailwindcss from "@tailwindcss/vite";
import { fileURLToPath } from "node:url";
import { loadEnv, mergeConfig } from "vite";
import { defineConfig } from "vitest/config";
import { webViteConfig } from "../web-shared/config/web-vite.ts";
import localMap from "./config/map.local.json" with { type: "json" };
import manifest from "./package.json" with { type: "json" };

const base = webViteConfig(5173, manifest.version);

export default defineConfig((environment) => {
  const env = loadEnv(
    environment.mode,
    fileURLToPath(new URL("../", import.meta.url)),
    "CAR_RENTAL_MAP_",
  );
  const map = environment.mode === "development" ? localMap : undefined;
  return mergeConfig(base(environment), {
    plugins: [tailwindcss()],
    test: {
      // Khởi động worker Node với múi giờ khác Việt Nam để bắt lỗi chuyển ngày.
      pool: "forks",
      env: { TZ: "America/Los_Angeles" },
    },
    define: {
      "import.meta.env.VITE_MAP_TILE_URL": JSON.stringify(
        env.CAR_RENTAL_MAP_TILE_URL ?? map?.tileUrl ?? "",
      ),
      "import.meta.env.VITE_MAP_ATTRIBUTION": JSON.stringify(
        env.CAR_RENTAL_MAP_ATTRIBUTION ?? map?.attribution ?? "",
      ),
      "import.meta.env.VITE_MAP_ATTRIBUTION_URL": JSON.stringify(
        env.CAR_RENTAL_MAP_ATTRIBUTION_URL ?? map?.attributionUrl ?? "",
      ),
    },
  });
});
