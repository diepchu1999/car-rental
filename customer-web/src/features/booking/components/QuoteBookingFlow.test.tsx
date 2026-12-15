// @vitest-environment jsdom
import { createApiClient, messageForErrorCode } from "@car-rental/web-shared";
import type { components } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  act,
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { StrictMode } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { App } from "../../../app/App";
import type { Booking, Quote, QuoteInput } from "../api/customer-bookings";

const startAt = "2099-06-01T02:00:00Z";
const endAt = "2099-06-01T08:00:00Z";
const selection = {
  vehicleCode: "XE-TEST01",
  startAt,
  endAt,
  driveMode: "SELF_DRIVE",
  pickupMethod: "BRANCH",
  rentalType: "HOURLY",
} satisfies QuoteInput;
const criteria = new URLSearchParams({
  latitude: "10.76",
  longitude: "106.66",
  startInclusive: startAt,
  endExclusive: endAt,
  rentalType: selection.rentalType,
  driveMode: selection.driveMode,
  radiusKm: "8",
}).toString();
const quoteSearch = `?${criteria}&vehicle=${selection.vehicleCode}`;
const quotesPath = "/api/v1/client/quotes";
const bookingsPath = "/api/v1/client/bookings";
const quote = {
  code: "BG-TEST01",
  ...selection,
  vehicle: { code: selection.vehicleCode, make: "Toyota", model: "Vios" },
  branch: {
    code: "CN-TEST01",
    name: "Chi nhánh Trung tâm",
    address: "25 Đường A",
  },
  lines: [
    { type: "HOURLY_PACKAGE", amount: 600000, startAt, hours: 4 },
    {
      type: "OVERAGE_HOURS",
      amount: 200000,
      startAt: "2099-06-01T06:00:00Z",
      hours: 2,
    },
  ],
  rentalAmount: 800000,
  insuranceFee: 47000,
  totalAmount: 847000,
} satisfies Quote;
const booking = {
  ...quote,
  code: "DT-9906-TEST01",
  branchCode: quote.branch.code,
  status: "PENDING_PAYMENT",
  deposit: 258000,
  balance: 589000,
} satisfies Booking;

function ok(data: unknown, status = 200) {
  return Response.json({ success: true, data, error: null }, { status });
}

function fail(code: components["schemas"]["ErrorCode"], status: number) {
  return Response.json(
    { success: false, data: null, error: { code } },
    { status },
  );
}

function showFlow(
  path: string,
  answer: (request: Request, url: URL) => Response | Promise<Response>,
) {
  window.history.replaceState(null, "", path);
  const requests: Request[] = [];
  const fetch = vi.fn<typeof globalThis.fetch>(async (request) => {
    if (!(request instanceof Request)) throw new Error("Expected a Request");
    requests.push(request);
    return answer(request, new URL(request.url));
  });
  const auth = {
    initialize: async () => true,
    login: vi.fn(async () => {}),
    logout: vi.fn(async () => {}),
    getAccessToken: async () => "test-customer",
  };
  const api = createApiClient({
    clientVersion: "0.0.1",
    getAccessToken: auth.getAccessToken,
    origin: "http://localhost:5173",
    fetch,
  });
  const view = render(
    <StrictMode>
      <QueryClientProvider client={new QueryClient()}>
        <App services={{ auth, api }} />
      </QueryClientProvider>
    </StrictMode>,
  );
  return { requests, unmount: view.unmount };
}

function bookingPosts(requests: Request[]) {
  return requests.filter(
    (request) =>
      request.method === "POST" &&
      new URL(request.url).pathname === bookingsPath,
  );
}

async function expectBookingHeader(code: string, status: string) {
  const title = await screen.findByRole("heading", {
    name: "Chi tiết đơn thuê",
  });
  const header = title.closest("header");
  if (!header) throw new Error("Thiếu tiêu đề đơn thuê");
  await within(header).findByText(status);
  expect(within(header).getByText(code)).toBeTruthy();
}

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  vi.useRealTimers();
  window.history.replaceState(null, "", "/");
  window.sessionStorage.clear();
  window.localStorage.clear();
});

describe("Danh sách và chi tiết đơn của khách", () => {
  const detailPath = `/don-cua-toi/${booking.code}`;
  const transfer = {
    accountNumber: "0000123456",
    accountHolder: "LOCAL TEST COMPANY",
    bankCode: "LOCAL-TEST-BANK",
    amount: booking.deposit,
    content: booking.code,
  };

  function pendingBooking(now = Date.now()) {
    return {
      ...booking,
      depositTransfer: transfer,
      depositStatus: "PENDING",
      depositDeclaredAt: null,
      holdExpiresAt: new Date(now + 120_000).toISOString(),
    } satisfies Booking;
  }

  it("đọc từng trang theo cursor nguyên bản và mở được chi tiết đơn", async () => {
    const opaqueCursor = "opaque+page/=2";
    const older = { ...booking, code: "DT-9906-OLDER1", status: "CANCELLED" };
    const { requests } = showFlow("/don-cua-toi", (_request, url) => {
      if (url.pathname !== bookingsPath) return ok(older);
      if (url.searchParams.has("cursor")) {
        return ok({ items: [older], hasMore: false, nextCursor: null });
      }
      return ok({ items: [booking], hasMore: true, nextCursor: opaqueCursor });
    });
    await screen.findByRole("link", { name: `Xem đơn ${booking.code}` });
    expect(requests.at(-1)?.url).toBe(`http://localhost:5173${bookingsPath}`);
    const requestsBeforeNextPage = requests.length;
    fireEvent.click(screen.getByRole("button", { name: "Xem thêm đơn" }));
    const olderLink = await screen.findByRole("link", {
      name: `Xem đơn ${older.code}`,
    });
    expect(screen.getAllByRole("listitem")).toHaveLength(2);
    expect(screen.queryByRole("button", { name: "Xem thêm đơn" })).toBeNull();
    const listReads = requests
      .slice(requestsBeforeNextPage)
      .map((request) => new URL(request.url))
      .filter((url) => url.pathname === bookingsPath);
    expect(listReads.map((url) => url.searchParams.get("cursor"))).toEqual([
      opaqueCursor,
    ]);
    fireEvent.click(olderLink);
    await expectBookingHeader(older.code, "Đã huỷ");
    expect(requests.at(-1)?.url).toBe(
      `http://localhost:5173${bookingsPath}/${older.code}`,
    );
  });

  it("hiện lịch giờ Việt Nam, chi nhánh và tổng tiền của từng đơn, kể cả khi mất thông tin hiển thị", async () => {
    const missing = {
      ...booking,
      code: "DT-9906-OLDER1",
      status: "FUTURE_STATUS",
      vehicle: null,
      branch: null,
      totalAmount: 1234567,
    };
    showFlow("/don-cua-toi", () =>
      ok({ items: [booking, missing], hasMore: false }),
    );
    const cards = await screen.findAllByRole("listitem");
    expect(cards).toHaveLength(2);
    const first = within(cards[0]!);
    expect(first.getByRole("heading", { name: "Toyota Vios" })).toBeTruthy();
    expect(first.getByText("Chờ trả cọc")).toBeTruthy();
    expect(first.getByText("09:00").closest("time")?.dateTime).toBe(startAt);
    expect(first.getByText("15:00").closest("time")?.dateTime).toBe(endAt);
    expect(first.getByText(quote.branch.name)).toBeTruthy();
    expect(first.getByText(quote.branch.address)).toBeTruthy();
    expect(first.getByText("847.000đ")).toBeTruthy();
    const second = within(cards[1]!);
    expect(
      second.getByRole("heading", { name: booking.vehicleCode }),
    ).toBeTruthy();
    expect(second.getByText("Không còn tra được thông tin xe.")).toBeTruthy();
    expect(
      second.getByText("Không còn tra được thông tin chi nhánh.").textContent,
    ).toContain(booking.branchCode);
    expect(
      second.getByText("Chưa rõ trạng thái").getAttribute("data-tone"),
    ).toBe("neutral");
    expect(second.getByText("1.234.567đ")).toBeTruthy();
  });

  it("giữ trang trước khi tải thêm lỗi và thử lại đúng cursor từ popup", async () => {
    const cursor = "cursor+/=";
    const cursors: string[] = [];
    const older = { ...booking, code: "DT-9906-OLDER1", status: "CONFIRMED" };
    showFlow("/don-cua-toi", (_, url) => {
      const next = url.searchParams.get("cursor");
      if (!next)
        return ok({ items: [booking], hasMore: true, nextCursor: cursor });
      cursors.push(next);
      return cursors.length === 1
        ? fail("INTERNAL_ERROR", 500)
        : ok({ items: [older], hasMore: false });
    });
    fireEvent.click(
      await screen.findByRole("button", { name: "Xem thêm đơn" }),
    );
    const retry = await screen.findByRole("button", { name: "Thử lại" });
    expect(screen.getByRole("main").contains(retry)).toBe(false);
    expect(
      screen.getByRole("link", { name: `Xem đơn ${booking.code}` }),
    ).toBeTruthy();
    fireEvent.click(retry);
    await screen.findByRole("link", { name: `Xem đơn ${older.code}` });
    expect(screen.getAllByRole("listitem")).toHaveLength(2);
    expect(screen.getByText("Đã xác nhận")).toBeTruthy();
    expect(cursors).toEqual([cursor, cursor]);
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("không hướng dẫn chuyển cọc khi đơn chờ thiếu hạn giữ chỗ", async () => {
    showFlow(detailPath, () =>
      ok({ ...pendingBooking(), holdExpiresAt: null }),
    );
    await screen.findByText("Chưa có thông tin về hạn giữ chỗ.");
    expect(screen.queryByRole("timer")).toBeNull();
    expect(screen.queryByText(transfer.accountNumber)).toBeNull();
    expect(
      screen.queryByRole("button", { name: "Tôi đã chuyển khoản" }),
    ).toBeNull();
    expect(screen.getByRole("button", { name: "Huỷ đơn" })).toBeTruthy();
  });

  it("hiện trạng thái trống khi khách chưa có đơn", async () => {
    showFlow("/don-cua-toi", () =>
      ok({ items: [], hasMore: false, nextCursor: null }),
    );
    await screen.findByText("Bạn chưa có đơn thuê.");
    expect(
      within(screen.getByRole("main"))
        .getByRole("link", { name: "Tìm xe" })
        .getAttribute("href"),
    ).toBe("/");
  });

  it("sao chép nguyên bản thông tin chuyển cọc từ đơn", async () => {
    const writeText = vi.fn(async () => {});
    vi.stubGlobal(
      "navigator",
      Object.create(navigator, {
        clipboard: { value: { writeText } },
      }),
    );
    showFlow(detailPath, () => ok(pendingBooking()));
    await screen.findByRole("heading", { name: "Thông tin chuyển khoản cọc" });
    expect(screen.getByText("0000123456")).toBeTruthy();
    expect(screen.getByText("LOCAL TEST COMPANY")).toBeTruthy();
    expect(
      screen.getByText("Số tiền cọc").nextElementSibling?.textContent,
    ).toMatch(/258\.000/);
    for (const label of [
      "số tài khoản",
      "số tiền cọc",
      "nội dung chuyển khoản",
    ]) {
      fireEvent.click(
        screen.getByRole("button", { name: `Sao chép ${label}` }),
      );
    }
    expect(writeText.mock.calls).toEqual([
      ["0000123456"],
      ["258000"],
      [booking.code],
    ]);
    const message = "Đã sao chép nội dung chuyển khoản.";
    const notice = await screen.findByText(message);
    expect(notice.closest('[role="status"]')).toBeTruthy();
    expect(screen.getByRole("main").contains(notice)).toBe(false);
    fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
    expect(screen.queryByText(message)).toBeNull();
    fireEvent.click(
      screen.getByRole("button", { name: "Sao chép nội dung chuyển khoản" }),
    );
    await screen.findByText(message);
    writeText.mockRejectedValueOnce(new Error("Không được phép sao chép"));
    fireEvent.click(
      screen.getByRole("button", { name: "Sao chép nội dung chuyển khoản" }),
    );
    expect((await screen.findByRole("alert")).textContent).toBe(
      "Không sao chép được. Bạn có thể sao chép thủ công.",
    );
  });

  it("gửi báo chuyển cọc một lần và lấy hạn mới từ response", async () => {
    const now = Date.now();
    const pending = pendingBooking(now);
    const updated = {
      ...pending,
      depositStatus: "DECLARED",
      depositDeclaredAt: new Date(now).toISOString(),
      holdExpiresAt: new Date(now + 3 * 3_600_000).toISOString(),
    };
    let complete!: (response: Response) => void;
    const declaration = new Promise<Response>((resolve) => {
      complete = resolve;
    });
    const { requests } = showFlow(detailPath, (request) =>
      request.method === "POST" ? declaration : ok(pending),
    );
    expect((await screen.findByRole("timer")).textContent).toMatch(
      /^00:0[12]:/,
    );
    const submit = screen.getByRole("button", { name: "Tôi đã chuyển khoản" });
    act(() => {
      fireEvent.click(submit);
      fireEvent.click(submit);
    });
    await waitFor(() =>
      expect(requests.filter(({ method }) => method === "POST")).toHaveLength(
        1,
      ),
    );
    const post = requests.find(({ method }) => method === "POST");
    expect(post?.url).toBe(
      `http://localhost:5173${bookingsPath}/${booking.code}/deposit-declarations`,
    );
    expect(post?.body).toBeNull();
    expect(post?.headers.has("Idempotency-Key")).toBe(false);
    await act(async () => complete(ok(updated)));
    const notice = await screen.findByText("Đã báo chuyển cọc.");
    expect(notice.closest('[role="status"]')).toBeTruthy();
    expect(screen.getByRole("main").contains(notice)).toBe(false);
    expect(screen.getByText("Đang chờ kế toán đối chiếu.")).toBeTruthy();
    expect(screen.getByRole("timer").textContent).toMatch(
      /^(03:00:00|02:59:\d\d)$/,
    );
    expect(
      screen.queryByRole("button", { name: "Tôi đã chuyển khoản" }),
    ).toBeNull();
  });

  it.each(["mất phản hồi", "đã báo ở tab khác"])(
    "đọc lại đơn sau khi báo chuyển cọc gặp %s",
    async (scenario) => {
      const pending = pendingBooking();
      let handled = false;
      const { requests } = showFlow(detailPath, async (request) => {
        if (request.method === "POST") {
          handled = true;
          if (scenario === "mất phản hồi")
            throw new TypeError("Failed to fetch");
          return fail("DEPOSIT_ALREADY_DECLARED", 409);
        }
        return ok(
          handled ? { ...pending, depositStatus: "DECLARED" } : pending,
        );
      });
      const submit = await screen.findByRole("button", {
        name: "Tôi đã chuyển khoản",
      });
      const requestsBeforeSubmit = requests.length;
      fireEvent.click(submit);
      await screen.findByText("Đã báo chuyển cọc.");
      expect(screen.getByText("Đang chờ kế toán đối chiếu.")).toBeTruthy();
      expect(
        requests.slice(requestsBeforeSubmit).map(({ method }) => method),
      ).toEqual(["POST", "GET"]);
      expect(screen.queryByRole("alert")).toBeNull();
      expect(
        screen.queryByRole("button", { name: "Tôi đã chuyển khoản" }),
      ).toBeNull();
    },
  );

  it("dẫn khách tới đăng ký ngân hàng theo lỗi của backend", async () => {
    showFlow(detailPath, (request) =>
      request.method === "POST"
        ? fail("BANK_ACCOUNT_REQUIRED", 422)
        : ok(pendingBooking()),
    );
    fireEvent.click(
      await screen.findByRole("button", { name: "Tôi đã chuyển khoản" }),
    );
    expect((await screen.findByRole("alert")).textContent).toContain(
      messageForErrorCode("BANK_ACCOUNT_REQUIRED"),
    );
    const register = screen.getByRole("link", {
      name: "Đăng ký tài khoản ngân hàng",
    });
    expect(register.getAttribute("href")).toBe("/tai-khoan-ngan-hang");
    expect(screen.getByRole("main").contains(register)).toBe(false);
    fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
    expect(screen.queryByRole("alert")).toBeNull();
    expect(
      within(screen.getByRole("main")).getByRole("link", {
        name: "Đăng ký tài khoản ngân hàng",
      }),
    ).toBeTruthy();
  });

  it("dừng hướng dẫn chuyển cọc khi server báo hết hạn trước đồng hồ trên máy", async () => {
    const pending = pendingBooking();
    const { requests } = showFlow(detailPath, (request) =>
      request.method === "POST" ? fail("HOLD_EXPIRED", 409) : ok(pending),
    );
    const submit = await screen.findByRole("button", {
      name: "Tôi đã chuyển khoản",
    });
    const before = requests.length;
    fireEvent.click(submit);
    expect((await screen.findByRole("alert")).textContent).toContain(
      messageForErrorCode("HOLD_EXPIRED"),
    );
    expect(requests.slice(before).map(({ method }) => method)).toEqual([
      "POST",
      "GET",
    ]);
    expect(screen.getByRole("timer").textContent).toBe("00:00:00");
    expect(screen.queryByText(transfer.accountNumber)).toBeNull();
    expect(
      screen.queryByRole("button", { name: "Tôi đã chuyển khoản" }),
    ).toBeNull();
    expect(
      screen.getByRole("button", { name: "Cập nhật trạng thái" }),
    ).toBeTruthy();
  });

  it("về 0 thì đọc lại đơn và bỏ hướng dẫn chuyển khoản ngay khi chờ server", async () => {
    vi.useFakeTimers({ toFake: ["Date"] });
    const now = Date.now();
    const pending = {
      ...pendingBooking(now),
      holdExpiresAt: new Date(now + 100).toISOString(),
    };
    let finish!: (response: Response) => void;
    const reread = new Promise<Response>((resolve) => {
      finish = resolve;
    });
    let expireRequested = false;
    let autoRefreshFinished = false;
    const { requests } = showFlow(detailPath, () => {
      if (autoRefreshFinished) return ok({ ...pending, status: "CANCELLED" });
      return expireRequested ? reread : ok(pending);
    });
    await screen.findByRole("heading", { name: "Thông tin chuyển khoản cọc" });
    const requestsBeforeExpiry = requests.length;
    expireRequested = true;
    vi.setSystemTime(now + 100);
    await waitFor(() =>
      expect(requests).toHaveLength(requestsBeforeExpiry + 1),
    );
    expect(screen.getByRole("timer").textContent).toBe("00:00:00");
    expect(
      screen.queryByRole("heading", { name: "Thông tin chuyển khoản cọc" }),
    ).toBeNull();
    expect(
      screen.queryByRole("button", { name: "Tôi đã chuyển khoản" }),
    ).toBeNull();
    await act(async () => finish(ok(pending)));
    const refresh = await screen.findByRole("button", {
      name: "Cập nhật trạng thái",
    });
    await expectBookingHeader(booking.code, "Chờ trả cọc");
    expect(requests).toHaveLength(requestsBeforeExpiry + 1);
    autoRefreshFinished = true;
    fireEvent.click(refresh);
    await expectBookingHeader(booking.code, "Đã huỷ");
    expect(
      requests.slice(requestsBeforeExpiry).map(({ method }) => method),
    ).toEqual(["GET", "GET"]);
    expect(screen.queryByRole("button", { name: "Huỷ đơn" })).toBeNull();
  });

  it("cho huỷ đơn cũ khi có xác nhận và giữ dữ liệu giá sau khi huỷ", async () => {
    const legacy = { ...pendingBooking(), depositTransfer: null };
    const { requests } = showFlow(detailPath, (request) =>
      ok(
        request.method === "POST" ? { ...legacy, status: "CANCELLED" } : legacy,
      ),
    );
    await screen.findByText("Đơn này chưa có thông tin chuyển khoản cọc.");
    expect(
      screen.queryByRole("button", { name: "Tôi đã chuyển khoản" }),
    ).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Huỷ đơn" }));
    const dialog = await screen.findByRole("dialog");
    const keep = within(dialog).getByRole("button", { name: "Giữ đơn" });
    expect(document.activeElement).toBe(keep);
    fireEvent.click(keep);
    expect(requests.every(({ method }) => method === "GET")).toBe(true);
    fireEvent.click(screen.getByRole("button", { name: "Huỷ đơn" }));
    fireEvent.click(
      await screen.findByRole("button", { name: "Xác nhận huỷ đơn" }),
    );
    await expectBookingHeader(booking.code, "Đã huỷ");
    expect(
      screen.getByText("Đã huỷ đơn.").closest('[role="status"]'),
    ).toBeTruthy();
    const posts = requests.filter(({ method }) => method === "POST");
    expect(posts.map(({ url }) => new URL(url).pathname)).toEqual([
      `${bookingsPath}/${booking.code}/cancel`,
    ]);
    expect(posts[0]?.body).toBeNull();
    expect(screen.getByText("Cọc").nextElementSibling?.textContent).toMatch(
      /258\.000/,
    );
    expect(screen.queryByRole("button", { name: "Huỷ đơn" })).toBeNull();
  });

  it.each([
    ["CONFIRMED", "Đã xác nhận"],
    ["FUTURE_STATUS", "Chưa rõ trạng thái"],
  ])("chỉ đọc đơn ở trạng thái %s", async (status, label) => {
    showFlow(detailPath, () => ok({ ...pendingBooking(), status }));
    await expectBookingHeader(booking.code, label);
    expect(
      screen.queryByRole("heading", { name: "Thông tin chuyển khoản cọc" }),
    ).toBeNull();
    expect(screen.queryByRole("button", { name: "Huỷ đơn" })).toBeNull();
  });
});

it("tạo một báo giá từ đúng lựa chọn và đọc lại bằng mã sau khi tải trang", async () => {
  const freshQuote = {
    ...quote,
    expiresAt: new Date(Date.now() + 3600000).toISOString(),
  };
  const first = showFlow(`/bao-gia${quoteSearch}`, (request) =>
    ok(freshQuote, request.method === "POST" ? 201 : 200),
  );
  await screen.findByText("Toyota Vios");
  const [post, ...otherPosts] = first.requests.filter(
    (request) => request.method === "POST",
  );
  expect(otherPosts).toHaveLength(0);
  expect(post?.url).toBe(`http://localhost:5173${quotesPath}`);
  expect(post?.headers.get("Authorization")).toBe("Bearer test-customer");
  expect(await post?.json()).toEqual(selection);
  expect(window.location.pathname + window.location.search).toBe(
    `/bao-gia/${quote.code}${quoteSearch}`,
  );
  expect(screen.getByText("Gói thuê theo giờ · 4 giờ")).toBeTruthy();
  expect(screen.getByText("Giờ thuê vượt gói · 2 giờ")).toBeTruthy();
  expect(
    screen.getByText("Phí bảo hiểm").nextElementSibling?.textContent,
  ).toMatch(/47\.000/);
  expect(screen.getByText("Tổng cộng").nextElementSibling?.textContent).toMatch(
    /847\.000/,
  );
  expect(screen.getByText("Số tiền cọc hiện sau khi tạo đơn.")).toBeTruthy();
  expect(screen.queryByText("Cọc")).toBeNull();
  expect(screen.queryByText("Phần còn lại")).toBeNull();
  first.unmount();

  const reread = showFlow(
    window.location.pathname + window.location.search,
    () =>
      ok({ ...freshQuote, branch: { ...quote.branch, address: "30 Đường B" } }),
  );
  await screen.findByText("30 Đường B");
  expect(reread.requests.every((request) => request.method === "GET")).toBe(
    true,
  );
  expect(reread.requests.at(-1)?.url).toBe(
    `http://localhost:5173${quotesPath}/${quote.code}`,
  );
});

it("hiện vé theo giờ Việt Nam và từng mức tăng, khoản tiền do server trả", async () => {
  const friday = "2026-12-18T01:00:00Z";
  const pricedQuote = {
    ...quote,
    rentalType: "DAILY",
    startAt: friday,
    endAt: "2026-12-22T08:30:00Z",
    lines: [
      {
        type: "DAY_BLOCK",
        dayType: "WEEKDAY",
        startAt: friday,
        hours: 24,
        uplift: 0,
        amount: 1_990_000,
      },
      {
        type: "DAY_BLOCK",
        dayType: "WEEKEND",
        startAt: "2026-12-19T01:00:00Z",
        hours: 24,
        uplift: 0.2,
        amount: 2_401_000,
      },
      {
        type: "DAY_BLOCK",
        dayType: "HOLIDAY",
        startAt: "2026-12-20T01:00:00Z",
        hours: 24,
        uplift: 0.37,
        amount: 2_837_000,
      },
      {
        type: "DAY_BLOCK",
        dayType: "WEEKDAY",
        startAt: "2026-12-21T01:00:00Z",
        hours: 24,
        amount: 3_010_000,
      },
    ],
    rentalAmount: 10_238_000,
    insuranceFee: 137_000,
    totalAmount: 10_375_000,
  } satisfies Quote;
  showFlow(`/bao-gia/${quote.code}`, () => ok(pricedQuote));
  await screen.findByRole("heading", { name: "Chi tiết giá" });

  const pickup = screen.getByText("Nhận xe", { exact: true }).parentElement;
  const dropoff = screen.getByText("Trả xe", { exact: true }).parentElement;
  expect(pickup?.textContent).toContain("08:00");
  expect(pickup?.textContent).toContain("T6 18/12");
  expect(dropoff?.textContent).toContain("15:30");
  expect(dropoff?.textContent).toContain("T3 22/12");

  const priceRow = (amount: string) =>
    screen.getByText(amount, { exact: true }).closest("dd")?.parentElement
      ?.textContent;
  const weekday = priceRow("1.990.000đ");
  const weekend = priceRow("2.401.000đ");
  const holiday = priceRow("2.837.000đ");
  const missingUplift = priceRow("3.010.000đ");
  expect(weekday).toContain("Ngày thường");
  expect(weekday).not.toContain("%");
  expect(weekend).toContain("Cuối tuần");
  expect(weekend).toContain("+20%");
  expect(holiday).toContain("Ngày lễ");
  expect(holiday).toContain("+37%");
  expect(missingUplift).toContain("Ngày thường");
  expect(missingUplift).not.toContain("%");

  expect(screen.getByText("Tiền thuê").nextElementSibling?.textContent).toBe(
    "10.238.000đ",
  );
  expect(screen.getByText("Phí bảo hiểm").nextElementSibling?.textContent).toBe(
    "137.000đ",
  );
  expect(screen.getByText("Tổng cộng").nextElementSibling?.textContent).toBe(
    "10.375.000đ",
  );
  expect(screen.getByText("Số tiền cọc hiện sau khi tạo đơn.")).toBeTruthy();
  expect(screen.queryByText("Cọc")).toBeNull();
  expect(screen.queryByText("Phần còn lại")).toBeNull();
});

it("chặn hai lần bấm và phát lại cùng UUID sau khi mất phản hồi tạo đơn", async () => {
  const now = Date.now();
  const deadline = now + 60000;
  const clock = vi.spyOn(Date, "now").mockReturnValue(now);
  let rejectRequest!: (error: Error) => void;
  const lostResponse = new Promise<Response>((_, reject) => {
    rejectRequest = reject;
  });
  let attempts = 0;
  const { requests, unmount } = showFlow(
    `/bao-gia/${quote.code}`,
    (request, url) => {
      if (request.method === "POST") {
        return ++attempts === 1 ? lostResponse : ok(booking, 201);
      }
      return url.pathname.startsWith(quotesPath)
        ? ok({ ...quote, expiresAt: new Date(deadline).toISOString() })
        : ok(booking);
    },
  );
  const book = await screen.findByRole("button", { name: "Đặt xe" });
  expect(bookingPosts(requests)).toHaveLength(0);
  act(() => {
    fireEvent.click(book);
    fireEvent.click(book);
  });
  await waitFor(() => expect(bookingPosts(requests)).toHaveLength(1));
  clock.mockReturnValue(deadline + 1);
  await act(async () => rejectRequest(new TypeError("Failed to fetch")));
  expect((await screen.findByRole("alert")).textContent).toContain(
    messageForErrorCode("INTERNAL_ERROR"),
  );
  fireEvent.click(screen.getByRole("button", { name: "Đặt xe" }));
  await expectBookingHeader(booking.code, "Chờ trả cọc");
  const posts = bookingPosts(requests);
  expect(posts).toHaveLength(2);
  const key = posts[0]?.headers.get("Idempotency-Key");
  expect(key).toMatch(
    /^[\da-f]{8}-[\da-f]{4}-4[\da-f]{3}-[89ab][\da-f]{3}-[\da-f]{12}$/i,
  );
  expect(posts[1]?.headers.get("Idempotency-Key")).toBe(key);
  for (const request of posts)
    expect(await request.json()).toEqual({ quoteCode: quote.code });
  expect(window.location.pathname).toBe(`/don-cua-toi/${booking.code}`);
  expect(screen.getByText("Cọc").nextElementSibling?.textContent).toMatch(
    /258\.000/,
  );
  expect(
    screen.getByText("Phần còn lại").nextElementSibling?.textContent,
  ).toMatch(/589\.000/);
  expect(window.sessionStorage.length).toBe(0);
  expect(window.localStorage.length).toBe(0);

  unmount();
  const reread = showFlow(window.location.pathname, () =>
    ok({
      ...booking,
      vehicle: null,
      branch: null,
    }),
  );
  await screen.findByText("Không còn tra được thông tin xe.");
  expect(screen.getByText(/XE-TEST01/)).toBeTruthy();
  expect(screen.getByText(/CN-TEST01/)).toBeTruthy();
  expect(
    screen.getByText("Không còn tra được thông tin chi nhánh."),
  ).toBeTruthy();
  expect(reread.requests.every((request) => request.method === "GET")).toBe(
    true,
  );
});

it("lấy báo giá mới khi server báo hết hạn và dùng UUID khác cho báo giá mới", async () => {
  const replacement = { ...quote, code: "BG-TEST02" };
  let renewals = 0;
  const { requests } = showFlow(`/bao-gia/${quote.code}`, (request, url) => {
    if (request.method === "POST") {
      if (url.pathname === quotesPath)
        return ++renewals === 1
          ? fail("INTERNAL_ERROR", 500)
          : ok(replacement, 201);
      return bookingPosts(requests).length === 1
        ? fail("QUOTE_EXPIRED", 422)
        : ok(booking, 201);
    }
    if (url.pathname.endsWith(replacement.code)) return ok(replacement);
    return url.pathname.startsWith(quotesPath) ? ok(quote) : ok(booking);
  });
  fireEvent.click(await screen.findByRole("button", { name: "Đặt xe" }));
  const renew = await screen.findByRole("button", { name: "Tạo báo giá mới" });
  expect(screen.getByRole("main").contains(renew)).toBe(false);
  fireEvent.click(renew);
  await screen.findByText(messageForErrorCode("INTERNAL_ERROR"));
  expect(screen.getAllByRole("alert")).toHaveLength(1);
  fireEvent.click(screen.getByRole("button", { name: "Tạo báo giá mới" }));
  fireEvent.click(await screen.findByRole("button", { name: "Đặt xe" }));
  await expectBookingHeader(booking.code, "Chờ trả cọc");
  const renewalRequests = requests.filter(
    (request) =>
      request.method === "POST" && new URL(request.url).pathname === quotesPath,
  );
  expect(
    await Promise.all(renewalRequests.map((request) => request.json())),
  ).toEqual([selection, selection]);
  const posts = bookingPosts(requests);
  expect(posts).toHaveLength(2);
  expect(posts[1]?.headers.get("Idempotency-Key")).not.toBe(
    posts[0]?.headers.get("Idempotency-Key"),
  );
  expect(await posts[1]?.json()).toEqual({ quoteCode: replacement.code });
});

it("đọc được báo giá cũ đã hết hạn, giữ mã xe dự phòng và tạo báo giá mới", async () => {
  const replacement = { ...quote, code: "BG-TEST02" };
  const { requests } = showFlow(
    `/bao-gia/${quote.code}${quoteSearch}`,
    (request, url) => {
      if (request.method === "POST") return ok(replacement, 201);
      if (url.pathname.endsWith(replacement.code)) return ok(replacement);
      return ok({
        ...quote,
        expiresAt: "2000-06-01T02:00:00Z",
        vehicle: null,
        branch: null,
      });
    },
  );
  const renew = await screen.findByRole("button", { name: "Tạo báo giá mới" });
  expect(screen.getByRole("alert").textContent).toBe("Báo giá đã hết hạn.");
  expect(screen.getByText(/XE-TEST01/)).toBeTruthy();
  expect(
    screen.getByText("Không còn tra được thông tin chi nhánh."),
  ).toBeTruthy();
  expect(screen.queryByRole("button", { name: "Đặt xe" })).toBeNull();
  expect(bookingPosts(requests)).toHaveLength(0);
  const readCount = requests.length;
  expect(readCount).toBeGreaterThan(0);
  expect(
    requests.every(
      (request) =>
        request.method === "GET" &&
        new URL(request.url).pathname === `${quotesPath}/${quote.code}`,
    ),
  ).toBe(true);

  fireEvent.click(renew);
  await screen.findByRole("button", { name: "Đặt xe" });
  expect(window.location.pathname + window.location.search).toBe(
    `/bao-gia/${replacement.code}${quoteSearch}`,
  );
  const [renewal, ...reads] = requests.slice(readCount);
  expect(renewal?.method).toBe("POST");
  expect(renewal?.url).toBe(`http://localhost:5173${quotesPath}`);
  expect(await renewal?.json()).toEqual(selection);
  expect(reads.length).toBeGreaterThan(0);
  expect(
    reads.every(
      (request) =>
        request.method === "GET" &&
        new URL(request.url).pathname === `${quotesPath}/${replacement.code}`,
    ),
  ).toBe(true);
});

it("chỉ đọc trang đầu để dẫn tới đơn đang chờ trả cọc", async () => {
  const { requests } = showFlow(`/bao-gia/${quote.code}`, (request, url) => {
    if (request.method === "POST")
      return fail("BOOKING_PENDING_PAYMENT_EXISTS", 409);
    return url.pathname === bookingsPath
      ? ok({ items: [booking], hasMore: true, nextCursor: "next-page" })
      : ok(quote);
  });
  fireEvent.click(await screen.findByRole("button", { name: "Đặt xe" }));
  const link = await screen.findByRole("link", {
    name: "Mở đơn đang chờ trả cọc",
  });
  expect(link.getAttribute("href")).toBe(`/don-cua-toi/${booking.code}`);
  expect(screen.getByRole("main").contains(link)).toBe(false);
  expect(
    requests
      .filter(
        (request) =>
          request.method === "GET" &&
          new URL(request.url).pathname === bookingsPath,
      )
      .map((request) => new URL(request.url).search),
  ).toEqual(["?limit=1"]);
});

it.each([
  ["VEHICLE_NOT_AVAILABLE", 409, "Tìm xe khác cùng khung giờ", `/?${criteria}`],
  ["IDENTITY_CARD_NOT_VERIFIED", 403, "Về Giấy tờ", "/giay-to"],
  ["DRIVER_LICENSE_NOT_VERIFIED", 403, "Về Giấy tờ", "/giay-to"],
  ["IDEMPOTENCY_KEY_REUSED", 409, "Về trang tìm xe", `/?${criteria}`],
] as const)(
  "hiện lỗi %s và dẫn tới cách xử lý",
  async (code, status, label, href) => {
    showFlow(`/bao-gia/${quote.code}${quoteSearch}`, (request) =>
      request.method === "POST" ? fail(code, status) : ok(quote),
    );
    fireEvent.click(await screen.findByRole("button", { name: "Đặt xe" }));
    expect((await screen.findByRole("alert")).textContent).toContain(
      messageForErrorCode(code),
    );
    const recovery = screen.getByRole("link", { name: label });
    expect(recovery.getAttribute("href")).toBe(href);
    expect(screen.getByRole("main").contains(recovery)).toBe(false);
    if (code === "IDEMPOTENCY_KEY_REUSED") {
      expect(screen.queryByRole("button", { name: "Đặt xe" })).toBeNull();
    }
  },
);
