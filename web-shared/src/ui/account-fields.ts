import type { components } from "../api/generated/schema.js";

const roleLabels: Readonly<Partial<Record<string, string>>> = {
  CUSTOMER: "Khách thuê",
  ADMIN: "Quản trị hệ thống",
  BRANCH_MANAGER: "Quản lý chi nhánh",
  BRANCH_STAFF: "Nhân viên chi nhánh",
  DELIVERY_STAFF: "Nhân viên giao xe",
  DRIVER: "Tài xế",
  ACCOUNTANT: "Kế toán",
  OPERATIONS_MANAGER: "Quản lý vận hành",
  DOCUMENT_VERIFIER: "Nhân viên xác minh giấy tờ",
};

const dateFormat = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});

/** Chỉ đổi cách hiển thị dữ liệu theo ngôn ngữ giao diện. */
export function accountFields(
  account: components["schemas"]["CurrentAccountResponse"],
) {
  const consentedAt = account.consentedAt
    ? Date.parse(account.consentedAt)
    : NaN;
  return [
    { label: "Mã tài khoản", value: account.code },
    { label: "Số điện thoại", value: account.phoneNumber },
    {
      label: "Vai trò",
      value:
        account.roles
          .map((role) =>
            Object.hasOwn(roleLabels, role) ? roleLabels[role] : "Vai trò mới",
          )
          .join(", ") || "Chưa được gán",
    },
    { label: "Chi nhánh", value: account.branchCode ?? "Chưa được gán" },
    {
      label: "Phiên bản điều khoản",
      value: account.termsVersion ?? "Chưa ghi nhận",
    },
    {
      label: "Đồng ý lúc",
      value: Number.isFinite(consentedAt)
        ? dateFormat.format(consentedAt)
        : "Chưa ghi nhận",
    },
  ];
}
