import { readFileSync } from "node:fs";
import { expect, it } from "vitest";
import spec from "../../../../car-rental-api/openapi/openapi.json";
import { rejectionGuidance } from "./rejection-guidance";

it("giữ đủ mã OpenAPI và đúng từng câu hướng dẫn đã chốt tại BR-130", () => {
  const schema =
    spec.components.schemas.DocumentStatusResponse.properties.rejectionCode;
  const codes = schema.anyOf.flatMap((entry) => entry.enum ?? []);
  expect(codes).toHaveLength(6);
  expect(Object.keys(rejectionGuidance).sort()).toEqual(codes.sort());
  const rules = readFileSync(
    new URL(
      "../../../../car-rental-docs/vi/business/business-rules.md",
      import.meta.url,
    ),
    "utf8",
  );
  const table =
    rules.split("**Câu hướng dẫn hiện cho khách**")[1]?.split("Câu cho")[0] ??
    "";
  for (const [code, text] of Object.entries(rejectionGuidance)) {
    expect(table).toContain(`| \`${code}\` | ${text} |`);
  }
});
