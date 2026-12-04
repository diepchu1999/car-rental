// @vitest-environment jsdom
import { createApiClient } from "@car-rental/web-shared";
import type { components } from "@car-rental/web-shared";
import { afterEach, expect, it, vi } from "vitest";
import { submitDocument } from "./customer-documents";
import type { DocumentFields } from "../types";

const base = new Date("2026-12-03T03:30:00Z").getTime();
const signal = () => new AbortController().signal;
const license = {
  documentType: "DRIVER_LICENSE",
  number: "LOCAL-TEST-LICENSE",
  licenseClass: "B",
  issuedOn: "2025-01-01",
  automaticOnly: false,
  expiresOn: "2035-01-01",
} satisfies DocumentFields;

function http(
  data:
    | components["schemas"]["DocumentUploadResponse"]
    | components["schemas"]["DocumentSubmissionResponse"],
) {
  return Response.json({ success: true, data, error: null }, { status: 201 });
}

function upload(code: string, expires: number) {
  return http({
    code,
    expiresAt: new Date(expires).toISOString(),
    uploadUrl: `http://localhost:9000/private/${code}?signature=fake`,
  });
}

function png() {
  return new File(["test"], "local.png", { type: "image/png" });
}

function clients() {
  const backend = vi.fn<typeof globalThis.fetch>();
  const storage = vi.fn<typeof globalThis.fetch>();
  vi.stubGlobal("fetch", storage);
  const api = createApiClient({
    origin: "http://localhost:5173",
    clientVersion: "0.0.1",
    getAccessToken: async () => "local-customer-test",
    fetch: backend,
  });
  return { backend, storage, api };
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

it("đổi link đã hết hạn, tải từng ảnh trực tiếp và gửi hai mã AN dù URL trước đã hết hạn", async () => {
  let now = base;
  vi.spyOn(Date, "now").mockImplementation(() => now);
  const { backend, storage, api } = clients();
  backend
    .mockResolvedValueOnce(upload("AN-OLD001", base - 1))
    .mockResolvedValueOnce(upload("AN-FRONT1", base + 1000))
    .mockResolvedValueOnce(upload("AN-BACK01", base + 10000))
    .mockResolvedValueOnce(http({ code: "GT-LOCAL1", status: "PENDING" }));
  storage.mockImplementationOnce(async () => {
    now += 2000;
    return new Response(null, { status: 200 });
  });
  storage.mockResolvedValueOnce(new Response(null, { status: 200 }));

  const front = new File(["local fake"], "local.heic");
  const back = png();
  const result = await submitDocument(api, license, front, back, signal());
  expect(result.code).toBe("GT-LOCAL1");
  const puts = storage.mock.calls.map(([input, options]) => ({
    url: String(input),
    method: options?.method,
    contentType: new Headers(options?.headers).get("Content-Type"),
    authorization: new Headers(options?.headers).get("Authorization"),
    credentials: options?.credentials,
    body: options?.body,
  }));
  expect(puts).toEqual([
    {
      url: "http://localhost:9000/private/AN-FRONT1?signature=fake",
      method: "PUT",
      contentType: "image/heic",
      authorization: null,
      credentials: "omit",
      body: front,
    },
    {
      url: "http://localhost:9000/private/AN-BACK01?signature=fake",
      method: "PUT",
      contentType: "image/png",
      authorization: null,
      credentials: "omit",
      body: back,
    },
  ]);
  const requests = backend.mock.calls.map(([input]) => {
    if (!(input instanceof Request)) throw new Error("Thiếu request backend.");
    return input;
  });
  const payloads = await Promise.all(requests.map((request) => request.json()));
  expect(payloads).toEqual([
    { documentType: "DRIVER_LICENSE", side: "FRONT" },
    { documentType: "DRIVER_LICENSE", side: "FRONT" },
    { documentType: "DRIVER_LICENSE", side: "BACK" },
    { ...license, frontUploadCode: "AN-FRONT1", backUploadCode: "AN-BACK01" },
  ]);
  expect(
    requests.every(
      (request) =>
        request.headers.get("Authorization") === "Bearer local-customer-test",
    ),
  ).toBe(true);
});

it("lấy liên kết mới khi PUT bị từ chối đúng lúc liên kết hết hạn", async () => {
  let now = base;
  vi.spyOn(Date, "now").mockImplementation(() => now);
  const { backend, storage, api } = clients();
  backend
    .mockResolvedValueOnce(upload("AN-OLD001", base + 1000))
    .mockResolvedValueOnce(upload("AN-FRONT1", base + 10000))
    .mockResolvedValueOnce(upload("AN-BACK01", base + 10000))
    .mockResolvedValueOnce(http({ code: "GT-LOCAL1" }));
  storage.mockImplementationOnce(async () => {
    now += 2000;
    return new Response(null, { status: 403 });
  });
  storage.mockImplementation(async () => new Response(null, { status: 200 }));
  await expect(
    submitDocument(api, license, png(), png(), signal()),
  ).resolves.toMatchObject({ code: "GT-LOCAL1" });
  expect(storage).toHaveBeenCalledTimes(3);
  expect(String(storage.mock.calls[1]?.[0])).toContain("AN-FRONT1");
});

it("ảnh sai loại hoặc hơn 5.000.000 byte bị báo ngay trước khi xin liên kết", async () => {
  const { backend, storage, api } = clients();
  const large = new File([new Uint8Array(5_000_001)], "large.png", {
    type: "image/png",
  });
  const wrong = new File(["text"], "non-image.txt", { type: "text/plain" });
  await expect(
    submitDocument(api, license, png(), large, signal()),
  ).rejects.toMatchObject({ code: "DOCUMENT_IMAGE_TOO_LARGE" });
  await expect(
    submitDocument(api, license, png(), wrong, signal()),
  ).rejects.toMatchObject({ code: "DOCUMENT_IMAGE_INVALID" });
  expect(backend).not.toHaveBeenCalled();
  expect(storage).not.toHaveBeenCalled();
});

it("PUT mặt sau lỗi khi link còn hạn thì báo đúng mặt và không nộp hồ sơ", async () => {
  vi.spyOn(Date, "now").mockReturnValue(base);
  const { backend, storage, api } = clients();
  backend
    .mockResolvedValueOnce(upload("AN-FRONT1", base + 10000))
    .mockResolvedValueOnce(upload("AN-BACK01", base + 10000));
  storage
    .mockResolvedValueOnce(new Response(null, { status: 200 }))
    .mockResolvedValueOnce(new Response(null, { status: 403 }));
  await expect(
    submitDocument(api, license, png(), png(), signal()),
  ).rejects.toMatchObject({ side: "BACK" });
  expect(backend).toHaveBeenCalledTimes(2);
});
