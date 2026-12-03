import tailwindcss from "@tailwindcss/vite";
import { defineConfig, mergeConfig } from "vite";
import { webViteConfig } from "../web-shared/config/web-vite.ts";
import manifest from "./package.json" with { type: "json" };

const base = webViteConfig(5173, manifest.version);

export default defineConfig((environment) =>
  mergeConfig(base(environment), { plugins: [tailwindcss()] }),
);
