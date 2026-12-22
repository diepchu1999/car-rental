// @vitest-environment jsdom
import { createApiClient } from "@car-rental/web-shared";
import type { components } from "@car-rental/web-shared";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, expect, it, vi } from "vitest";
import { BankAccountPage } from "./BankAccountPage";

function show(fetch: typeof globalThis.fetch) {
  const api = createApiClient({
    origin: "http://localhost:5173",
    clientVersion: "0.0.1",
    getAccessToken: async () => "test-token",
    fetch,
  });
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <BankAccountPage api={api} onSignIn={vi.fn()} />
    </QueryClientProvider>,
  );
}

const sample = {
  bankCode: "LOCAL-TEST",
  accountHolder: "LOCAL FAKE CUSTOMER",
  accountNumber: "000012345",
} satisfies components["schemas"]["BankAccountResponse"];

function response(data: components["schemas"]["BankAccountResponse"] | null) {
  return data
    ? Response.json({ success: true, data, error: null })
    : Response.json(
        {
          success: false,
          data: null,
          error: { code: "BANK_ACCOUNT_NOT_FOUND" },
        },
        { status: 404 },
      );
}

afterEach(cleanup);

it("đăng ký, thay thế và đọc lại số tài khoản giữ nguyên các số 0 đầu", async () => {
  let current: components["schemas"]["BankAccountResponse"] | null = null;
  const fetch = vi.fn<typeof globalThis.fetch>(async (input) => {
    if (!(input instanceof Request)) throw new Error("Thiếu request.");
    expect(new URL(input.url).pathname).toBe(
      "/api/v1/client/accounts/me/bank-account",
    );
    expect(input.headers.get("Authorization")).toBe("Bearer test-token");
    if (input.method === "PUT")
      current =
        (await input.json()) as components["schemas"]["UpdateBankAccountRequest"];
    return response(current);
  });
  const view = show(fetch);
  fireEvent.click(
    await screen.findByRole("button", { name: "Đăng ký tài khoản" }),
  );
  fireEvent.change(screen.getByLabelText("Mã ngân hàng"), {
    target: { value: sample.bankCode },
  });
  fireEvent.change(screen.getByLabelText("Số tài khoản"), {
    target: { value: sample.accountNumber },
  });
  fireEvent.change(screen.getByLabelText("Chủ tài khoản"), {
    target: { value: sample.accountHolder },
  });
  fireEvent.click(screen.getByRole("button", { name: "Lưu tài khoản" }));
  await screen.findByText(sample.accountNumber);
  const saved = screen.getByRole("status");
  expect(saved.textContent).toBe("Đã lưu tài khoản ngân hàng.");
  expect(view.container.contains(saved)).toBe(false);
  fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
  expect(screen.queryByRole("status")).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "Cập nhật tài khoản" }));
  fireEvent.change(screen.getByLabelText("Số tài khoản"), {
    target: { value: "0000999" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Lưu tài khoản" }));
  await screen.findByText("0000999");
  expect(screen.getByRole("status").textContent).toBe(
    "Đã lưu tài khoản ngân hàng.",
  );
  expect(current).toEqual({ ...sample, accountNumber: "0000999" });
  view.unmount();
  show(fetch);
  await screen.findByText("0000999");
  expect(fetch).toHaveBeenCalledTimes(4);
});

it("lưu tài khoản lỗi để nguyên biểu mẫu và giữ tài khoản cũ khi khách huỷ sửa", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValueOnce(response(sample))
    .mockResolvedValueOnce(
      Response.json(
        { success: false, data: null, error: { code: "INVALID_REQUEST" } },
        { status: 400 },
      ),
    );
  const view = show(fetch);
  fireEvent.click(
    await screen.findByRole("button", { name: "Cập nhật tài khoản" }),
  );
  fireEvent.change(screen.getByLabelText("Số tài khoản"), {
    target: { value: "0000900" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Lưu tài khoản" }));
  const error = await screen.findByRole("alert");
  expect(error.textContent).toContain("không hợp lệ");
  expect(view.container.contains(error)).toBe(false);
  expect(screen.getByDisplayValue("0000900")).toBeTruthy();
  fireEvent.click(screen.getByRole("button", { name: "Huỷ" }));
  expect(screen.getByText(sample.accountNumber)).toBeTruthy();
});

it("báo trường thiếu trong popup và focus lại ở mỗi lần lưu", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValueOnce(response(sample));
  show(fetch);
  fireEvent.click(
    await screen.findByRole("button", { name: "Cập nhật tài khoản" }),
  );
  const bankCode = screen.getByLabelText("Mã ngân hàng");
  fireEvent.change(bankCode, { target: { value: "" } });
  fireEvent.change(screen.getByLabelText("Số tài khoản"), {
    target: { value: "" },
  });
  const save = screen.getByRole("button", { name: "Lưu tài khoản" });
  fireEvent.click(save);
  expect(screen.getByRole("alert").textContent).toBe(
    "Vui lòng nhập trường “Mã ngân hàng”.",
  );
  expect(document.activeElement).toBe(bankCode);
  fireEvent.click(screen.getByRole("button", { name: "Đóng thông báo" }));
  expect(screen.queryByRole("alert")).toBeNull();
  fireEvent.click(save);
  expect(screen.getByRole("alert").textContent).toContain("Mã ngân hàng");
  expect(document.activeElement).toBe(bankCode);
  expect(fetch).toHaveBeenCalledTimes(1);
});
