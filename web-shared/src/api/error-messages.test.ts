import { describe, expect, it } from "vitest";
import spec from "../../../car-rental-api/openapi/openapi.json";
import { errorMessages, messageForErrorCode } from "./error-messages.js";

describe("Thông báo lỗi tiếng Việt", () => {
  it("có thông báo cho mọi mã lỗi trong đặc tả backend đang lưu", () => {
    const codes: string[] = spec.components.schemas.ErrorCode.enum;
    expect(codes.length).toBeGreaterThan(0);
    const missing = codes.filter((code) => !Object.hasOwn(errorMessages, code));
    expect(missing).toEqual([]);
    for (const code of codes) {
      expect(messageForErrorCode(code).trim(), code).not.toBe("");
    }
  });

  it("dùng câu chung khi backend có giá trị enum mới, kể cả tên thuộc prototype", () => {
    for (const code of ["FUTURE_ERROR", "constructor", "__proto__"]) {
      expect(messageForErrorCode(code)).toBe(errorMessages.INTERNAL_ERROR);
    }
  });
});
