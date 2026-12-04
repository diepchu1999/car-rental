import type { WebServices } from "@car-rental/web-shared";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { documentsKey, listDocuments } from "../api/customer-documents";
import { rejectionMessage } from "../rejection-guidance";
import { documentLabels } from "../types";
import type { DocumentHead, DocumentStatus, DocumentType } from "../types";
import { DocumentForm } from "./DocumentForm";

const statusLabels = {
  PENDING: "Chờ xác minh",
  VERIFIED: "Đã xác minh",
  REJECTED: "Bị từ chối",
  SUPERSEDED: "Đã được thay bằng bản khác",
} satisfies Record<NonNullable<DocumentStatus["status"]>, string>;

const dateFormatter = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});

function documentDate(value?: string | null) {
  const date = value ? Date.parse(value) : NaN;
  return Number.isFinite(date) ? dateFormatter.format(date) : "Chưa có";
}

function DocumentMetadata({ entry }: { entry: DocumentStatus }) {
  return (
    <dl className="mt-2 grid gap-2 text-sm sm:grid-cols-2">
      <div>
        <dt className="text-muted">Mã hồ sơ</dt>
        <dd className="font-semibold">{entry.code ?? "Chưa có"}</dd>
      </div>
      <div>
        <dt className="text-muted">Ngày nộp</dt>
        <dd className="font-semibold">{documentDate(entry.submittedAt)}</dd>
      </div>
      {entry.documentType === "DRIVER_LICENSE" && (
        <div>
          <dt className="text-muted">Ngày cấp</dt>
          <dd className="font-semibold">{documentDate(entry.issuedOn)}</dd>
        </div>
      )}
      <div>
        <dt className="text-muted">Ngày hết hạn</dt>
        <dd className="font-semibold">{documentDate(entry.expiresOn)}</dd>
      </div>
    </dl>
  );
}

function Versions({ head }: { head?: DocumentHead }) {
  const latest = head?.latestSubmission;
  const active = head?.activeVerifiedSubmission;
  const hasEarlierVerified = active && active.code !== latest?.code;
  return (
    <div className="mt-4 grid gap-3">
      {latest ? (
        <div className="rounded-xl bg-surface p-4">
          <h3 className="font-semibold">Bản nộp mới nhất</h3>
          <p className="text-sm font-semibold text-accent-strong">
            {latest.status && Object.hasOwn(statusLabels, latest.status)
              ? statusLabels[latest.status]
              : "Chưa rõ trạng thái"}
          </p>
          <DocumentMetadata entry={latest} />
          {latest.status === "REJECTED" && (
            <div className="mt-3 grid gap-1 rounded-lg border border-line bg-white p-3">
              <p>{rejectionMessage(latest.rejectionCode)}</p>
              {latest.rejectionNote && (
                <p className="text-sm whitespace-pre-wrap wrap-anywhere text-muted">
                  {latest.rejectionNote}
                </p>
              )}
            </div>
          )}
        </div>
      ) : (
        <p className="text-sm text-muted">Bạn chưa nộp giấy tờ này.</p>
      )}
      {hasEarlierVerified && (
        <div className="rounded-xl border border-line p-4">
          <h3 className="font-semibold">Bản cũ đã xác minh</h3>
          <DocumentMetadata entry={active} />
          <p className="mt-2 text-sm text-muted">
            Bản này vẫn dùng được đến khi bản mới được xác minh hoặc đến ngày
            hết hạn, tùy mốc nào đến trước.
          </p>
        </div>
      )}
      {active?.documentType === "DRIVER_LICENSE" && !active.issuedOn && (
        <p className="text-sm text-muted">
          Bản đã xác minh chưa có ngày cấp. Hãy nộp lại giấy phép lái xe có ngày
          cấp để đặt xe.
        </p>
      )}
    </div>
  );
}

/** Theo dõi bản nộp mới và bản đã xác minh dùng để xét điều kiện thuê (BR-130). */
export function DocumentsPage({
  api,
  onSignIn,
}: {
  api: WebServices["api"];
  onSignIn: () => void;
}) {
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<DocumentType | null>(null);
  const [notice, setNotice] = useState("");
  const documents = useQuery({
    queryKey: documentsKey,
    queryFn: ({ signal }) => listDocuments(api, signal),
    retry: false,
  });

  return (
    <div className="mx-auto grid max-w-3xl gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="customer-title">Giấy tờ</h1>
        {documents.isSuccess && (
          <button
            type="button"
            className="customer-button"
            disabled={documents.isFetching}
            onClick={() => void documents.refetch()}
          >
            Cập nhật trạng thái
          </button>
        )}
      </div>
      {documents.isPending && <p role="status">Đang tải trạng thái giấy tờ…</p>}
      {notice && (
        <p
          role="status"
          className="rounded-xl bg-soft p-3 font-semibold text-accent-strong"
        >
          {notice}
        </p>
      )}
      {documents.isError && (
        <PrivateApiError
          error={documents.error}
          onSignIn={onSignIn}
          onRetry={() => void documents.refetch()}
        />
      )}
      {documents.data &&
        (Object.keys(documentLabels) as DocumentType[]).map((type) => {
          const head = documents.data.find(
            (entry) => entry.documentType === type,
          );
          const open = editing === type;
          const label = type === "IDENTITY_CARD" ? "CCCD" : "GPLX";
          return (
            <section
              key={type}
              className="customer-card sm:p-6"
              aria-labelledby={`document-${type}`}
            >
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 id={`document-${type}`} className="text-xl font-bold">
                  {documentLabels[type]}
                </h2>
                {editing === null && (
                  <button
                    type="button"
                    className="customer-button"
                    onClick={() => {
                      setEditing(type);
                      setNotice("");
                    }}
                  >
                    {head?.latestSubmission
                      ? `Nộp bản ${label} mới`
                      : `Nộp ${label}`}
                  </button>
                )}
              </div>
              <Versions head={head} />
              {open && (
                <DocumentForm
                  api={api}
                  type={type}
                  onSignIn={onSignIn}
                  onCancel={() => setEditing(null)}
                  onSubmitted={(code) => {
                    setEditing(null);
                    setNotice(
                      `Đã nộp ${label}${code ? ` (${code})` : ""}. Hãy theo dõi kết quả xác minh tại đây.`,
                    );
                    void queryClient.invalidateQueries({
                      queryKey: documentsKey,
                    });
                  }}
                />
              )}
            </section>
          );
        })}
    </div>
  );
}
