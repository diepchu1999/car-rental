import type { WebServices } from "@car-rental/web-shared";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { NoticeNotification } from "../../../shared/components/Notification";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import {
  ProfilePage,
  ProfileIcon,
  ProfileSectionHeading,
} from "../../../shared/components/ProfilePage";
import { documentsKey, listDocuments } from "../api/customer-documents";
import { rejectionMessage } from "../rejection-guidance";
import { documentLabels } from "../types";
import type { DocumentHead, DocumentStatus, DocumentType } from "../types";
import { DocumentForm } from "./DocumentForm";

const statuses = {
  PENDING: { label: "Chờ xác minh", color: "bg-warn-bg text-warn-ink" },
  VERIFIED: { label: "Đã xác minh", color: "bg-ok-bg text-ok-ink" },
  REJECTED: { label: "Bị từ chối", color: "bg-danger-bg text-danger" },
  SUPERSEDED: {
    label: "Đã được thay bằng bản khác",
    color: "bg-neutral-bg text-neutral-ink",
  },
} satisfies Record<
  NonNullable<DocumentStatus["status"]>,
  { label: string; color: string }
>;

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
    <dl className="profile-fields">
      <div>
        <dt>Mã hồ sơ</dt>
        <dd>{entry.code ?? "Chưa có"}</dd>
      </div>
      <div>
        <dt>Ngày nộp</dt>
        <dd>{documentDate(entry.submittedAt)}</dd>
      </div>
      {entry.documentType === "DRIVER_LICENSE" && (
        <div>
          <dt>Ngày cấp</dt>
          <dd>{documentDate(entry.issuedOn)}</dd>
        </div>
      )}
      <div>
        <dt>Ngày hết hạn</dt>
        <dd>{documentDate(entry.expiresOn)}</dd>
      </div>
    </dl>
  );
}

function Versions({ head }: { head?: DocumentHead }) {
  const latest = head?.latestSubmission;
  const active = head?.activeVerifiedSubmission;
  const hasEarlierVerified = active && active.code !== latest?.code;
  const badge =
    latest?.status && Object.hasOwn(statuses, latest.status)
      ? statuses[latest.status]
      : {
          label: "Chưa rõ trạng thái",
          color: "bg-neutral-bg text-neutral-ink",
        };
  return (
    <div className="mt-5 grid min-w-0 gap-5">
      {latest ? (
        <div>
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-line pb-3">
            <h3 className="font-sans font-semibold">Bản nộp mới nhất</h3>
            <span
              className={`rounded-full px-2.5 py-1 text-[0.8125rem] font-semibold ${badge.color}`}
            >
              {badge.label}
            </span>
          </div>
          <DocumentMetadata entry={latest} />
          {latest.status === "REJECTED" && (
            <div className="mt-5 grid gap-2 rounded-r-lg border-l-3 border-danger bg-danger-bg p-4 text-danger">
              <p>{rejectionMessage(latest.rejectionCode)}</p>
              {latest.rejectionNote && (
                <p className="text-sm whitespace-pre-wrap wrap-anywhere text-ink">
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
        <div className="rounded-r-lg border-l-3 border-accent bg-soft p-4">
          <h3 className="flex items-center gap-2 font-sans font-semibold">
            <ProfileIcon name="check" />
            Bản cũ đã xác minh
          </h3>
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
    <ProfilePage
      title="Giấy tờ"
      description="Nộp giấy tờ của bạn và theo dõi kết quả xác minh."
      action={
        documents.isSuccess && (
          <button
            type="button"
            className="ui-button"
            disabled={documents.isFetching}
            onClick={() => void documents.refetch()}
          >
            <ProfileIcon name="refresh" /> Cập nhật trạng thái
          </button>
        )
      }
    >
      {documents.isPending && (
        <p role="status" className="profile-section">
          Đang tải trạng thái giấy tờ…
        </p>
      )}
      {notice && <NoticeNotification message={notice} tone="success" />}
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
              className="profile-section"
              aria-labelledby={`document-${type}`}
            >
              <ProfileSectionHeading
                icon={type === "IDENTITY_CARD" ? "document" : "car"}
                id={`document-${type}`}
                title={documentLabels[type]}
              >
                {editing === null && (
                  <button
                    type="button"
                    className="ui-button"
                    onClick={() => {
                      setEditing(type);
                      setNotice("");
                    }}
                  >
                    <ProfileIcon name="upload" />
                    {head?.latestSubmission
                      ? `Nộp bản ${label} mới`
                      : `Nộp ${label}`}
                  </button>
                )}
              </ProfileSectionHeading>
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
    </ProfilePage>
  );
}
