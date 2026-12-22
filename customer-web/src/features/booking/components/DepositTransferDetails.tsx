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
    <section aria-labelledby="deposit-transfer-title">
      <h2 id="deposit-transfer-title">Thông tin chuyển khoản cọc</h2>
      {import.meta.env.DEV && (
        <p className="mt-3 text-sm font-semibold text-muted">
          Môi trường thử nghiệm. Không chuyển tiền thật.
        </p>
      )}
      <dl className="mt-2">
        {fields.map(({ label, value, copy }) => (
          <div key={label} className="booking-transfer-row">
            <dt className="text-sm text-muted">{label}</dt>
            <dd className="font-semibold tabular-nums wrap-anywhere">
              {value ?? "Chưa có thông tin"}
              {copy && (
                <button
                  className="booking-copy"
                  type="button"
                  aria-label={`Sao chép ${label.toLowerCase()}`}
                  onClick={() => void copyValue(label, copy)}
                >
                  <svg
                    width="19"
                    height="19"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    aria-hidden="true"
                  >
                    <path d="M8 8h12v13H8zm8-3V3H4v13h1" />
                  </svg>
                </button>
              )}
            </dd>
          </div>
        ))}
      </dl>
      {feedback && <NoticeNotification {...feedback} event={feedback} />}
    </section>
  );
}
