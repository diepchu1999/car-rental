import { webViteConfig } from "../web-shared/config/web-vite.ts";
import manifest from "./package.json" with { type: "json" };

export default webViteConfig(5174, manifest.version, {
  rolldownOptions: {
    output: {
      codeSplitting: {
        groups: [
          {
            name: "react",
            test: /[\\/]node_modules[\\/](?:react|react-dom|scheduler)[\\/]/,
            priority: 2,
          },
          {
            name: "antd",
            test: /[\/]node_modules[\/](?:antd|@ant-design|@rc-component)[\/]/,
            priority: 1,
          },
        ],
      },
    },
  },
});
