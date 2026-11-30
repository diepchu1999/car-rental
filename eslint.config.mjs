import tseslint from "typescript-eslint";

export default [
  { ignores: ["**/dist/", "**/coverage/", "web-shared/src/api/generated/"] },
  ...tseslint.configs.recommended,
];
