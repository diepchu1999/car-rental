import { useState } from "react";
import { NoticeNotification } from "../../../shared/components/Notification";
import type { DepositTransfer } from "../api/customer-bookings";
import { formatMoney } from "./RentalSummary";

/** Cho khách sao chép giá trị nguyên bản đã đóng băng theo BR-240. */
export function DepositTransferDetails({
  transfer,
}: {
  transfer: DepositTransfer;
}) {
  const [feedback, setFeedback] = useState<{
    message: string;
    tone: "error" | "success";
  } | null>(null);
  const fields = [
    { label: "Ngân hàng", value: transfer.bankCode },
    { label: "Chủ tài khoản", value: transfer.accountHolder },
    {
      label: "Số tài khoản",
      value: transfer.accountNumber,
      copy: transfer.accountNumber,
    },
    {
      label: "Số tiền cọc",
      value: formatMoney(transfer.amount),
      copy: transfer.amount?.toString(),
    },
    {
      label: "Nội dung chuyển khoản",
      value: transfer.content,
      copy: transfer.content,
    },
  ];

  async function copyValue(label: string, value: string) {
    try {
      await navigator.clipboard.writeText(value);
      setFeedback({
        tone: "success",
        message: `Đã sao chép ${label.toLowerCase()}.`,
      });
    } catch {
      setFeedback({
        tone: "error",
        message: "Không sao chép được. Bạn có thể sao chép thủ công.",
      });
    }
  }

  return (
    <section className="grid gap-3 rounded-xl border border-line p-4">
      <h2 className="text-lg font-bold">Thông tin chuyển khoản cọc</h2>
      {import.meta.env.DEV && (
        <p className="text-sm font-semibold">
          Môi trường thử nghiệm. Không chuyển tiền thật.
        </p>
      )}
      <dl className="divide-y divide-line">
        {fields.map(({ label, value, copy }) => (
          <div
            key={label}
            className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2 py-2"
          >
            <div className="min-w-0">
              <dt className="text-sm text-muted">{label}</dt>
              <dd className="font-semibold wrap-anywhere">
                {value ?? "Chưa có thông tin"}
              </dd>
            </div>
            {copy && (
              <button
                className="ui-button"
                type="button"
                aria-label={`Sao chép ${label.toLowerCase()}`}
                onClick={() => void copyValue(label, copy)}
              >
                Sao chép
              </button>
            )}
          </div>
        ))}
      </dl>
      {feedback && <NoticeNotification {...feedback} event={feedback} />}
    </section>
  );
}
