// @vitest-environment jsdom
import { createApiClient } from "@car-rental/web-shared";
import type { components } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  cleanup,
  fireEvent,
  render,
  screen,
  within,
} from "@testing-library/react";
import { afterEach, expect, it, vi } from "vitest";
import { DocumentsPage } from "./DocumentsPage";

type Head = components["schemas"]["DocumentHeadResponse"];
function envelope<T>(data: T, status = 200) {
  return Response.json({ success: true, data, error: null }, { status });
}

function show(fetch: typeof globalThis.fetch) {
  const api = createApiClient({
    origin: "http://localhost:5173",
    clientVersion: "0.0.1",
    getAccessToken: async () => "local-fixture",
    fetch,
  });
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <DocumentsPage api={api} onSignIn={vi.fn()} />
    </QueryClientProvider>,
  );
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it("hiện bản chờ, bản cũ đã xác minh và câu từ chối kèm ghi chú dạng văn bản", async () => {
  const heads = [
    {
      documentType: "DRIVER_LICENSE",
      latestSubmission: {
        documentType: "DRIVER_LICENSE",
        code: "GT-NEW001",
        status: "PENDING",
      },
      activeVerifiedSubmission: {
        documentType: "DRIVER_LICENSE",
        code: "GT-OLD001",
        status: "VERIFIED",
        issuedOn: "2025-01-01",
        expiresOn: "2035-01-01",
      },
    },
    {
      documentType: "IDENTITY_CARD",
      latestSubmission: {
        documentType: "IDENTITY_CARD",
        code: "GT-ID0001",
        status: "REJECTED",
        rejectionCode: "MISSING_SIDE",
        rejectionNote: "Thử: <b>mặt sau</b>",
      },
    },
  ] satisfies Head[];
  show(async () => envelope(heads));
  await screen.findByText("GT-NEW001");
  const license = within(
    screen.getByRole("region", { name: "Giấy phép lái xe" }),
  );
  expect(license.getByText("Chờ xác minh")).toBeTruthy();
  expect(license.getByText("GT-OLD001")).toBeTruthy();
  expect(license.getByText(/Bản này vẫn dùng được/)).toBeTruthy();
  expect(
    screen.getByText(
      "Còn thiếu ảnh một mặt. Hãy tải đủ cả mặt trước và mặt sau.",
    ),
  ).toBeTruthy();
  const note = screen.getByText("Thử: <b>mặt sau</b>");
  expect(note.querySelector("b")).toBeNull();
});

it("nộp đủ trường CCCD, xem tên ảnh khi preview thất bại rồi đọc lại bản chờ", async () => {
  const NativeURL = URL;
  const revoke = vi.fn();
  vi.stubGlobal(
    "URL",
    class extends NativeURL {
      static createObjectURL = vi.fn(
        () => "blob:http://localhost:5173/local-fake",
      );
      static revokeObjectURL = revoke;
    },
  );
  const storage = vi.fn<typeof globalThis.fetch>(
    async () => new Response(null, { status: 200 }),
  );
  vi.stubGlobal("fetch", storage);
  let submitBody: unknown;
  const backend = vi.fn<typeof globalThis.fetch>(async (input) => {
    if (!(input instanceof Request)) throw new Error("Thiếu request.");
    const path = new URL(input.url).pathname;
    if (input.method === "GET") {
      return envelope(
        submitBody
          ? ([
              {
                documentType: "IDENTITY_CARD",
                latestSubmission: {
                  documentType: "IDENTITY_CARD",
                  code: "GT-CARD01",
                  status: "PENDING",
                },
              },
            ] satisfies Head[])
          : [],
      );
    }
    if (path.endsWith("document-uploads")) {
      const body =
        (await input.json()) as components["schemas"]["CreateDocumentUploadRequest"];
      const code = body.side === "FRONT" ? "AN-FRONT1" : "AN-BACK01";
      return envelope(
        {
          code,
          uploadUrl: `http://localhost:9000/test/${code}`,
          expiresAt: new Date(Date.now() + 300_000).toISOString(),
        } satisfies components["schemas"]["DocumentUploadResponse"],
        201,
      );
    }
    submitBody = await input.json();
    return envelope(
      {
        code: "GT-CARD01",
      } satisfies components["schemas"]["DocumentSubmissionResponse"],
      201,
    );
  });
  const view = show(backend);
  fireEvent.click(await screen.findByRole("button", { name: "Nộp CCCD" }));
  for (const [label, value] of Object.entries({
    "Số CCCD": "LOCAL-TEST-CARD",
    "Họ và tên": "LOCAL FAKE CUSTOMER",
    "Ngày sinh": "1990-01-01",
    "Ngày hết hạn": "2035-01-01",
  }))
    fireEvent.change(screen.getByLabelText(label), { target: { value } });
  fireEvent.change(screen.getByLabelText("Ảnh mặt trước"), {
    target: { files: [new File(["fake"], "card.heic")] },
  });
  const front = await screen.findByRole("img", {
    name: "Xem trước ảnh mặt trước",
  });
  fireEvent.error(front);
  expect(screen.getByText("card.heic")).toBeTruthy();
  expect(screen.getByText(/Trình duyệt chưa xem trước được/)).toBeTruthy();
  fireEvent.change(screen.getByLabelText("Ảnh mặt sau"), {
    target: { files: [new File(["fake"], "back.png", { type: "image/png" })] },
  });
  const form = screen
    .getByRole("button", { name: "Nộp giấy tờ" })
    .closest("form");
  if (!form) throw new Error("Thiếu biểu mẫu nộp giấy tờ.");
  fireEvent.submit(form);
  await screen.findByText("Chờ xác minh");
  const notice = screen.getByRole("status");
  expect(notice.textContent).toContain("Đã nộp CCCD");
  expect(view.container.contains(notice)).toBe(false);
  fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
  expect(screen.queryByRole("status")).toBeNull();
  expect(screen.getByText("Chờ xác minh")).toBeTruthy();
  expect(submitBody).toEqual({
    documentType: "IDENTITY_CARD",
    number: "LOCAL-TEST-CARD",
    fullName: "LOCAL FAKE CUSTOMER",
    birthDate: "1990-01-01",
    expiresOn: "2035-01-01",
    frontUploadCode: "AN-FRONT1",
    backUploadCode: "AN-BACK01",
  });
  expect(revoke).toHaveBeenCalledTimes(2);
  expect(
    backend.mock.calls.filter(
      ([request]) => request instanceof Request && request.method === "GET",
    ),
  ).toHaveLength(2);
});

it("giữ bản GPLX khi trạng thái mới chưa biết và đóng biểu mẫu mà không gửi", async () => {
  const fetch = vi.fn(async () =>
    envelope([
      {
        documentType: "DRIVER_LICENSE",
        latestSubmission: {
          code: "GT-NEW002",
          status: "FUTURE_STATUS",
          documentType: "DRIVER_LICENSE",
        },
        activeVerifiedSubmission: {
          code: "GT-OLD002",
          status: "VERIFIED",
          documentType: "DRIVER_LICENSE",
        },
      },
    ]),
  );
  show(fetch);
  await screen.findByText("Chưa rõ trạng thái");
  expect(screen.getByText("GT-OLD002")).toBeTruthy();
  expect(screen.getByText(/Bản đã xác minh chưa có ngày cấp/)).toBeTruthy();
  fireEvent.click(screen.getByRole("button", { name: "Nộp bản GPLX mới" }));
  fireEvent.change(screen.getByLabelText("Số GPLX"), {
    target: { value: "00123" },
  });
  fireEvent.click(screen.getByRole("checkbox"));
  fireEvent.click(screen.getByRole("button", { name: "Đóng biểu mẫu" }));
  expect(screen.queryByLabelText("Số GPLX")).toBeNull();
  expect(screen.getByText("GT-NEW002")).toBeTruthy();
  expect(fetch).toHaveBeenCalledTimes(1);
});
