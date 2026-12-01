import { webViteConfig } from "../web-shared/config/web-vite.ts";
import manifest from "./package.json" with { type: "json" };

export default webViteConfig(5173, manifest.version);
