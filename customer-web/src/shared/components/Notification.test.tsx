// @vitest-environment jsdom
import { ApiClientError, messageForErrorCode } from "@car-rental/web-shared";
import {
  act,
  cleanup,
  fireEvent,
  render,
  screen,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ErrorNotification, NoticeNotification } from "./Notification";

beforeEach(() => {
  const target = document.createElement("div");
  target.id = "notifications";
  document.body.append(target);
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  document.getElementById("notifications")?.remove();
});

describe("Thông báo nổi của khách thuê", () => {
  it("giữ lỗi, mã truy vết và thao tác xử lý cho tới khi khách đóng", () => {
    vi.useFakeTimers();
    const retry = vi.fn();
    const view = render(
      <ErrorNotification
        error={new ApiClientError("BANK_ACCOUNT_REQUIRED", 422, "req-19")}
      >
        <button type="button" onClick={retry}>
          Thử lại
        </button>
      </ErrorNotification>,
    );
    const popup = within(document.getElementById("notifications")!);
    expect(popup.getByRole("alert").textContent).toContain(
      messageForErrorCode("BANK_ACCOUNT_REQUIRED"),
    );
    expect(popup.getByText("Mã truy vết req-19")).toBeTruthy();
    expect(view.container.textContent).toBe("");

    act(() => vi.advanceTimersByTime(15_000));
    fireEvent.click(popup.getByRole("button", { name: "Thử lại" }));
    expect(retry).toHaveBeenCalledOnce();
    fireEvent.click(popup.getByRole("button", { name: "Đóng thông báo" }));
    expect(screen.queryByRole("alert")).toBeNull();
    expect(
      within(view.container).getByRole("button", { name: "Thử lại" }),
    ).toBeTruthy();
  });

  it("hiện lại cùng nội dung khi lượt gọi tiếp theo trả về một lỗi mới", () => {
    const view = render(
      <ErrorNotification error={new ApiClientError("INTERNAL_ERROR")} />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
    expect(screen.queryByRole("alert")).toBeNull();
    view.rerender(
      <ErrorNotification error={new ApiClientError("INTERNAL_ERROR")} />,
    );
    expect(screen.getByRole("alert")).toBeTruthy();
  });

  it("tự đóng thông báo thành công sau 6 giây và chờ khi nút đóng có focus", () => {
    vi.useFakeTimers();
    render(
      <NoticeNotification
        tone="success"
        message="Đã lưu tài khoản ngân hàng."
      />,
    );
    expect(screen.getByRole("status").textContent).toBe(
      "Đã lưu tài khoản ngân hàng.",
    );

    const close = screen.getByRole("button", { name: "Đóng thông báo" });
    fireEvent.focus(close);
    act(() => vi.advanceTimersByTime(6_000));
    expect(screen.getByRole("status")).toBeTruthy();
    fireEvent.blur(close);
    act(() => vi.advanceTimersByTime(5_999));
    expect(screen.getByRole("status")).toBeTruthy();
    act(() => vi.advanceTimersByTime(1));
    expect(screen.queryByRole("status")).toBeNull();
  });
});
