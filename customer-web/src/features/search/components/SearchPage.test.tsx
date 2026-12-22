// @vitest-environment jsdom
import { createApiClient } from "@car-rental/web-shared";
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
import L from "leaflet";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  readVietnamDate,
  vietnamDateLabel,
  vietnamDateTimeToIso,
} from "../search-criteria";
import { SearchPage } from "./SearchPage";

const searchPath =
  "/?latitude=10.76&longitude=106.66&startInclusive=2026-12-18T03%3A00%3A00.000Z&endExclusive=2026-12-18T09%3A00%3A00.000Z&rentalType=DAILY&driveMode=SELF_DRIVE";
const car = {
  code: "XE-TEST01",
  make: "Toyota",
  model: "Vios",
  seats: 5,
  transmission: "AUTOMATIC",
  fuelType: "PETROL",
  collateralFree: true,
  branch: {
    code: "CN-TEST01",
    name: "Chi nhánh Sài Gòn",
    address: "12 Nguyễn Huệ",
    latitude: 10.774,
    longitude: 106.703,
  },
  distanceMeters: 1200,
  rentalAmount: 2_200_000,
} satisfies components["schemas"]["SearchVehicleResponse"];

function page(
  items: components["schemas"]["SearchVehicleResponse"][],
  nextCursor: string | null = null,
) {
  const data = {
    items,
    nextCursor,
  } satisfies components["schemas"]["SearchVehiclesResponse"];
  return Response.json({ success: true, data, error: null });
}

function renderSearch(
  path: string,
  fetch = vi.fn<typeof globalThis.fetch>(async () => page([car])),
) {
  const token = vi.fn(async () => "private-token");
  const api = createApiClient({
    clientVersion: "0.0.1",
    getAccessToken: token,
    origin: "http://localhost:5173",
    fetch,
  });
  const { container } = render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={[path]}>
        <SearchPage api={api} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
  function request(index: number) {
    const request = fetch.mock.calls[index]?.[0];
    if (!(request instanceof Request)) throw new Error("Thiếu request tìm xe.");
    return { url: new URL(request.url), headers: request.headers };
  }
  return { container, fetch, token, request };
}

beforeEach(() => {
  // 00:05 ngày 17 tại Việt Nam, vẫn là ngày 16 ở Los Angeles.
  vi.setSystemTime(new Date("2026-12-16T17:05:00Z"));
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

function button(name: string | RegExp) {
  return screen.getByRole<HTMLButtonElement>("button", { name });
}

describe("Lịch nhận và trả xe theo ngày Việt Nam", () => {
  it("khoá hôm qua ở cả hai lịch, chọn Hôm nay từ tháng khác và giữ giờ đã nhập", () => {
    renderSearch("/");
    fireEvent.change(screen.getByLabelText("Giờ nhận"), {
      target: { value: "09:30" },
    });
    for (const name of [/Ngày nhận xe/, /Ngày trả xe/]) {
      fireEvent.click(button(name));
      expect(button(/16 tháng 12/).disabled).toBe(true);
      expect(button(/17 tháng 12.*hôm nay/).disabled).toBe(false);
      expect(button("Tháng trước").getAttribute("aria-disabled")).toBe("true");
      fireEvent.click(button("Tháng sau"));
      expect(button(/17 tháng 1, 2027/)).toBeTruthy();
      fireEvent.click(button("Hôm nay"));
      expect(screen.queryByRole("dialog")).toBeNull();
      expect(button(name).textContent).toContain("17/12");
    }
    expect(screen.getByLabelText<HTMLInputElement>("Giờ nhận").value).toBe(
      "09:30",
    );
    expect(screen.getByLabelText<HTMLInputElement>("Giờ trả").value).toBe("");
  });

  it("khoá ngày trả trước ngày nhận, kể cả lối tắt Hôm nay, và cho phép cùng ngày", () => {
    renderSearch("/");
    fireEvent.click(button(/Ngày nhận xe/));
    fireEvent.click(button(/19 tháng 12/));
    fireEvent.click(button(/Ngày trả xe/));
    expect(button("Hôm nay").disabled).toBe(true);
    expect(button(/18 tháng 12/).disabled).toBe(true);
    fireEvent.click(button(/19 tháng 12/));
    expect(button(/Ngày trả xe/).textContent).toContain("19/12");
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("chọn ngày trả trước thì không thể chọn ngày nhận sau đó", () => {
    renderSearch("/");
    fireEvent.click(button(/Ngày trả xe/));
    fireEvent.click(button(/19 tháng 12/));
    fireEvent.click(button(/Ngày nhận xe/));
    expect(button(/20 tháng 12/).disabled).toBe(true);
    expect(button(/19 tháng 12/).disabled).toBe(false);
    expect(button(/18 tháng 12/).disabled).toBe(false);
    expect(button("Tháng sau").getAttribute("aria-disabled")).toBe("true");
  });

  it("báo ngay giờ trả sai trong cùng ngày và chỉ tìm sau khi sửa", async () => {
    const { fetch, request } = renderSearch(
      "/?latitude=10.76&longitude=106.66",
    );
    for (const name of [/Ngày nhận xe/, /Ngày trả xe/]) {
      fireEvent.click(button(name));
      fireEvent.click(button("Hôm nay"));
    }
    fireEvent.change(screen.getByLabelText("Giờ nhận"), {
      target: { value: "10:00" },
    });
    const end = screen.getByLabelText("Giờ trả");
    for (const value of ["09:00", "10:00"]) {
      fireEvent.change(end, { target: { value } });
      expect(screen.getByRole("alert").textContent).toContain(
        "giờ trả phải sau giờ nhận",
      );
      expect(end.getAttribute("aria-invalid")).toBe("true");
      fireEvent.click(button("Đóng thông báo"));
      fireEvent.click(button("Tìm xe"));
      expect(document.activeElement).toBe(end);
      expect(fetch).not.toHaveBeenCalled();
    }
    fireEvent.change(end, { target: { value: "16:00" } });
    expect(screen.queryByRole("alert")).toBeNull();
    expect(end.hasAttribute("aria-invalid")).toBe(false);
    fireEvent.click(button("Tìm xe"));
    await screen.findByRole("heading", { name: "Toyota Vios" });
    expect(request(0).url.searchParams.get("startInclusive")).toBe(
      "2026-12-17T03:00:00.000Z",
    );
    expect(request(0).url.searchParams.get("endExclusive")).toBe(
      "2026-12-17T09:00:00.000Z",
    );
  });

  it("mở URL đảo ngày thì hiện lỗi, sửa ngày trả vẫn giữ giờ và tìm được", async () => {
    const { fetch, request } = renderSearch(
      searchPath.replace("18T09", "17T09"),
    );
    expect(screen.getByRole("alert").textContent).toContain(
      "cùng ngày hoặc sau ngày nhận",
    );
    fireEvent.click(button("Tìm xe"));
    expect(fetch).not.toHaveBeenCalled();
    fireEvent.click(button(/Ngày trả xe/));
    fireEvent.click(button(/18 tháng 12/));
    expect(screen.queryByRole("alert")).toBeNull();
    fireEvent.click(button("Tìm xe"));
    await screen.findByRole("heading", { name: "Toyota Vios" });
    expect(request(0).url.searchParams.get("endExclusive")).toBe(
      "2026-12-18T09:00:00.000Z",
    );
  });

  it("URL đã qua không tìm tự động và vẫn cho chọn lại từ hôm nay", () => {
    const { fetch } = renderSearch(searchPath.replaceAll("18T", "16T"));
    expect(screen.getByRole("alert").textContent).toContain(
      "Ngày nhận xe đã qua",
    );
    expect(fetch).not.toHaveBeenCalled();
    fireEvent.click(button(/Ngày nhận xe/));
    fireEvent.click(button("Hôm nay"));
    expect(screen.getByRole("alert").textContent).toContain(
      "Ngày trả xe đã qua",
    );
    fireEvent.click(button(/Ngày trả xe/));
    fireEvent.click(button("Hôm nay"));
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("đổi ngày lúc nửa đêm Việt Nam ngay khi lịch đang mở", () => {
    vi.useFakeTimers({ now: Date.parse("2026-12-17T16:59:59Z") });
    renderSearch("/");
    fireEvent.click(button(/Ngày nhận xe/));
    expect(button(/17 tháng 12.*hôm nay/).disabled).toBe(false);
    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(button(/17 tháng 12/).disabled).toBe(true);
    fireEvent.click(button("Hôm nay"));
    expect(button(/Ngày nhận xe/).textContent).toContain("18/12");
  });

  it("qua giao thừa khi đang mở lịch thì hiển thị tháng mới theo giờ Việt Nam", () => {
    vi.useFakeTimers({ now: Date.parse("2026-12-31T16:59:59Z") });
    renderSearch("/");
    fireEvent.click(button(/Ngày trả xe/));
    expect(button(/31 tháng 12.*hôm nay/).disabled).toBe(false);
    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(button(/, 1 tháng 1, 2027, hôm nay/).disabled).toBe(false);
    expect(button("Tháng trước").getAttribute("aria-disabled")).toBe("true");
  });
});

describe("Tìm xe công khai", () => {
  it("chỉ dùng ảnh bìa đã duyệt trên trang đầu với hai kích thước", () => {
    renderSearch("/");
    const cover = screen.getByRole("img", {
      name: "Ô tô trên một con phố Việt Nam",
    });
    expect(cover.getAttribute("srcset")).toMatch(
      /pho-viet-nho\.webp 800w, .*pho-viet\.webp 1500w/,
    );
    expect(cover.getAttribute("fetchpriority")).toBe("high");
  });

  it("giữ tiêu chí trên URL, gửi công khai, hiện tiền thuê, chi nhánh và đường dẫn xem giá", async () => {
    const { request, token } = renderSearch(
      searchPath + "&fuelType=PETROL&collateralFree=true",
    );
    const vehicle = await screen.findByRole("heading", { name: "Toyota Vios" });
    expect(vehicle).toBeTruthy();
    expect(
      screen.queryByRole("img", { name: "Ô tô trên một con phố Việt Nam" }),
    ).toBeNull();
    expect(screen.getByText(/2\.200\.000/)).toBeTruthy();
    expect(screen.getByText(/chưa gồm bảo hiểm/)).toBeTruthy();
    expect(screen.getByText("Miễn thế chấp")).toBeTruthy();
    expect(screen.getByText("12 Nguyễn Huệ")).toBeTruthy();
    expect(screen.getByText("Cách điểm tìm xe 1,2 km")).toBeTruthy();
    expect(
      within(screen.getByRole("region", { name: "Bản đồ tìm xe" })).getByTitle(
        "Chi nhánh Sài Gòn",
      ),
    ).toBeTruthy();
    expect(document.querySelector(".leaflet-tile")).toBeNull();
    const { url, headers } = request(0);
    expect(url.pathname).toBe("/api/v1/public/vehicles");
    expect(url.searchParams.get("fuelType")).toBe("PETROL");
    expect(url.searchParams.get("collateralFree")).toBe("true");
    expect(url.searchParams.has("radiusKm")).toBe(false);
    expect(headers.has("Authorization")).toBe(false);
    expect(token).not.toHaveBeenCalled();
    const quote = screen.getByRole("link", { name: "Xem giá Toyota Vios" });
    const destination = new URL(quote.getAttribute("href") ?? "", url.origin);
    expect(destination.pathname).toBe("/bao-gia");
    expect(destination.searchParams.get("vehicle")).toBe(car.code);
    destination.searchParams.delete("vehicle");
    expect(destination.searchParams.toString()).toBe(
      new URL(
        searchPath + "&fuelType=PETROL&collateralFree=true",
        url.origin,
      ).searchParams.toString(),
    );
  });

  it("dùng nguyên cursor và bỏ cursor khi đổi bộ lọc, gộp ghim của cùng một chi nhánh", async () => {
    const next = "opaque+cursor=/a";
    const fetch = vi
      .fn<typeof globalThis.fetch>()
      .mockImplementationOnce(async () => page([car], next))
      .mockImplementationOnce(async () =>
        page([{ ...car, code: "XE-TEST02", model: "Yaris" }]),
      )
      .mockImplementationOnce(async () => page([]));
    const { request } = renderSearch(searchPath, fetch);
    fireEvent.click(await screen.findByRole("button", { name: "Xem thêm xe" }));
    await screen.findByRole("heading", { name: "Toyota Yaris" });
    expect(screen.getByRole("heading", { name: "Toyota Vios" })).toBeTruthy();
    expect(screen.getAllByTitle("Chi nhánh Sài Gòn")).toHaveLength(1);
    const continuation = request(1).url.searchParams;
    expect(continuation.get("cursor")).toBe(next);
    continuation.delete("cursor");
    expect(continuation.toString()).toBe(
      request(0).url.searchParams.toString(),
    );
    fireEvent.click(screen.getByText("Bộ lọc", { selector: "summary" }));
    const fuelChip = screen.getByRole("button", { name: "Xe điện" });
    fireEvent.click(fuelChip);
    const fuelSelect = screen.getByLabelText<HTMLSelectElement>("Nhiên liệu");
    expect(fuelSelect.value).toBe("ELECTRIC");
    expect(fuelChip.getAttribute("aria-pressed")).toBe("true");
    fireEvent.change(fuelSelect, { target: { value: "PETROL" } });
    expect(fuelChip.getAttribute("aria-pressed")).toBe("false");
    fireEvent.click(fuelChip);
    fireEvent.change(screen.getByLabelText("Bán kính (km)"), {
      target: { value: "12.5" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Áp dụng bộ lọc" }));
    await screen.findByText(/Chưa tìm thấy xe phù hợp/);
    const changed = request(2).url.searchParams;
    expect(changed.get("fuelType")).toBe("ELECTRIC");
    expect(changed.get("radiusKm")).toBe("12.5");
    expect(changed.has("cursor")).toBe(false);
    expect(screen.queryByRole("heading", { name: "Toyota Vios" })).toBeNull();
  });

  it("hiện popup lỗi khoảng thuê với mã truy vết và cho thử lại", async () => {
    const fetch = vi
      .fn<typeof globalThis.fetch>()
      .mockImplementationOnce(async () =>
        Response.json(
          {
            success: false,
            data: null,
            error: { code: "RENTAL_DURATION_TOO_SHORT" },
          },
          {
            status: 422,
            headers: { "X-Request-Id": "search-request-01" },
          },
        ),
      )
      .mockImplementationOnce(async () => page([car]));
    const { container, request } = renderSearch(
      searchPath.replace("DAILY", "HOURLY").replace("T09%3A", "T04%3A"),
      fetch,
    );
    const alert = await screen.findByRole("alert");
    expect(alert.textContent).toContain(
      "Thời gian thuê ngắn hơn mức tối thiểu của gói.",
    );
    expect(alert.textContent).toContain("search-request-01");
    expect(container.contains(alert)).toBe(false);
    expect(request(0).url.searchParams.get("rentalType")).toBe("HOURLY");
    fireEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    await screen.findByRole("heading", { name: "Toyota Vios" });
    expect(screen.queryByRole("alert")).toBeNull();
    expect(request(1).url.searchParams.toString()).toBe(
      request(0).url.searchParams.toString(),
    );
  });

  it("hiện lại lỗi nhập liệu đã đóng và đưa focus về trường còn thiếu", () => {
    const { container, fetch } = renderSearch("/");
    const find = screen.getByRole("button", { name: "Tìm xe" });
    fireEvent.click(find);

    const alert = screen.getByRole("alert");
    const map = screen.getByRole("button", { name: "Chọn trên bản đồ" });
    expect(alert.textContent).toBe("Hãy chọn vị trí tìm xe trên bản đồ.");
    expect(container.contains(alert)).toBe(false);
    expect(map.getAttribute("aria-invalid")).toBe("true");
    expect(document.activeElement).toBe(map);
    fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
    expect(screen.queryByRole("alert")).toBeNull();

    fireEvent.click(find);
    expect(screen.getByRole("alert").textContent).toBe(alert.textContent);
    fireEvent.click(map);
    fireEvent.click(screen.getByRole("button", { name: "Ghim tâm bản đồ" }));
    expect(screen.queryByRole("alert")).toBeNull();

    fireEvent.click(find);
    expect(screen.getByRole("alert").textContent).toBe(
      "Hãy chọn đủ ngày và giờ nhận, trả xe.",
    );
    const startDay = screen.getByRole("button", { name: /Ngày nhận xe/ });
    expect(startDay.getAttribute("aria-invalid")).toBe("true");
    expect(document.activeElement).toBe(startDay);
    expect(fetch).not.toHaveBeenCalled();
  });

  it("đưa lỗi nhập giá ở bộ lọc lên popup và giữ ràng buộc của ô số", async () => {
    const { fetch } = renderSearch(searchPath);
    await screen.findByRole("heading", { name: "Toyota Vios" });
    const filters = screen.getByText("Bộ lọc", { selector: "summary" });
    fireEvent.click(filters);
    const price = screen.getByRole("spinbutton", { name: "Tiền thuê từ (đ)" });
    fireEvent.change(price, { target: { value: "100.5" } });
    fireEvent.click(filters);
    fireEvent.click(screen.getByRole("button", { name: "Áp dụng bộ lọc" }));
    expect(screen.getByRole("alert").textContent).toBe(
      "Hãy nhập số hợp lệ cho “Tiền thuê từ (đ)”.",
    );
    expect(price.getAttribute("aria-invalid")).toBe("true");
    expect(filters.closest("details")?.open).toBe(true);
    expect(document.activeElement).toBe(price);
    expect(fetch).toHaveBeenCalledTimes(1);
    fireEvent.change(price, { target: { value: "100" } });
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("cho đặt ghim thủ công khi khách từ chối vị trí", async () => {
    const getCurrentPosition = vi.fn((_success, error: () => void) => error());
    vi.stubGlobal(
      "navigator",
      Object.create(window.navigator, {
        geolocation: { value: { getCurrentPosition } },
      }),
    );
    const { fetch } = renderSearch("/");
    expect(getCurrentPosition).not.toHaveBeenCalled();
    fireEvent.click(
      screen.getByRole("button", { name: "Dùng vị trí hiện tại" }),
    );
    expect((await screen.findByRole("alert")).textContent).toMatch(
      /Không lấy được vị trí/,
    );
    fireEvent.click(screen.getByRole("button", { name: "Ghim tâm bản đồ" }));
    await waitFor(() =>
      expect(screen.getByTitle("Điểm tìm xe đã chọn")).toBeTruthy(),
    );
    expect(fetch).not.toHaveBeenCalled();
  });

  it("đổi giờ theo lịch Việt Nam sang UTC và giữ đúng ngày khi mở URL", () => {
    const instant = "2026-12-17T17:05:00.000Z";
    expect(
      new Date(instant).getTimezoneOffset(),
      "Vitest customer-web phải chạy theo giờ Los Angeles (UTC−08:00 ở fixture tháng 12).",
    ).toBe(480);
    const early = readVietnamDate(instant);
    expect.soft(early?.getDate()).toBe(18);
    expect.soft(early?.getHours()).toBe(0);
    if (!early) throw new Error("Thiếu ngày giờ hợp lệ.");
    expect(vietnamDateLabel(early)).toBe("T6 18/12");
    expect(vietnamDateTimeToIso(early, "06:30")).toBe(
      "2026-12-17T23:30:00.000Z",
    );
  });

  it("tắt chuyển động Leaflet khi chọn điểm trong chế độ giảm chuyển động", () => {
    vi.stubGlobal("matchMedia", () => ({
      matches: true,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    }));
    const setView = vi.spyOn(L.Map.prototype, "setView");
    renderSearch("/");
    fireEvent.click(screen.getByRole("button", { name: "Chọn trên bản đồ" }));
    fireEvent.click(screen.getByRole("button", { name: "Ghim tâm bản đồ" }));
    expect(setView).toHaveBeenCalledWith(
      expect.any(Array),
      12,
      expect.objectContaining({ animate: false }),
    );
    expect(setView.mock.contexts[0]).toHaveProperty(
      "options",
      expect.objectContaining({
        zoomAnimation: false,
        fadeAnimation: false,
        markerZoomAnimation: false,
      }),
    );
  });
});
