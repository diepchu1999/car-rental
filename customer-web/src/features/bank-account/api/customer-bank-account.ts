import { ApiClientError, apiData } from "@car-rental/web-shared";
import type { components, WebServices } from "@car-rental/web-shared";

type Api = WebServices["api"];
export type BankAccount = components["schemas"]["BankAccountResponse"];
export type BankAccountInput =
  components["schemas"]["UpdateBankAccountRequest"];
export const bankAccountKey = ["customer", "bank-account"];
const path = "/api/v1/client/accounts/me/bank-account";

/** 404 với mã đã chốt là trạng thái chưa đăng ký của chính khách. */
export async function readBankAccount(api: Api, signal: AbortSignal) {
  try {
    return await apiData(api.GET(path, { signal }));
  } catch (error) {
    if (
      error instanceof ApiClientError &&
      error.code === "BANK_ACCOUNT_NOT_FOUND"
    ) {
      return null;
    }
    throw error;
  }
}

export function updateBankAccount(
  api: Api,
  body: BankAccountInput,
  signal: AbortSignal,
) {
  return apiData(api.PUT(path, { body, signal }));
}
