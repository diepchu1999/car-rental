import type { WebServices } from "@car-rental/web-shared";
import { useState } from "react";
import type { FormEvent } from "react";
import { useFormAction } from "../../../lib/use-form-action";
import { NoticeNotification } from "../../../shared/components/Notification";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import { useInputValidation } from "../../../shared/components/useInputValidation";
import {
  DocumentTransferError,
  submitDocument,
} from "../api/customer-documents";
import type { DocumentType } from "../types";
import { DocumentPhotoField } from "./DocumentPhotoField";

export function DocumentForm({
  api,
  type,
  onCancel,
  onSubmitted,
  onSignIn,
}: {
  api: WebServices["api"];
  type: DocumentType;
  onCancel: () => void;
  onSubmitted: (code: string | undefined) => void;
  onSignIn: () => void;
}) {
  const [front, setFront] = useState<File | null>(null);
  const [back, setBack] = useState<File | null>(null);
  const action = useFormAction();
  const validation = useInputValidation();
  const transferError =
    action.error instanceof DocumentTransferError ? action.error : null;
  const notice = validation.issue ?? transferError;
  const isIdentityCard = type === "IDENTITY_CARD";

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!validation.check(event.currentTarget) || !front || !back) return;
    const data = new FormData(event.currentTarget);
    const fields = {
      documentType: type,
      number: String(data.get("number") ?? ""),
      expiresOn: String(data.get("expiresOn") ?? ""),
      ...(isIdentityCard
        ? {
            fullName: String(data.get("fullName") ?? ""),
            birthDate: String(data.get("birthDate") ?? ""),
          }
        : {
            licenseClass: String(data.get("licenseClass") ?? ""),
            issuedOn: String(data.get("issuedOn") ?? ""),
            automaticOnly: data.has("automaticOnly"),
          }),
    };
    void action.run(async (signal) => {
      const submission = await submitDocument(api, fields, front, back, signal);
      signal.throwIfAborted();
      onSubmitted(submission.code);
    });
  }

  return (
    <form
      className="mt-6 border-t border-dashed border-line pt-5"
      onSubmit={submit}
      autoComplete="off"
      noValidate
    >
      <fieldset disabled={action.working} className="grid min-w-0 gap-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <label className="ui-field">
            {isIdentityCard ? "Số CCCD" : "Số GPLX"}
            <input
              name="number"
              required
              autoComplete="off"
              spellCheck={false}
            />
          </label>
          {isIdentityCard ? (
            <>
              <label className="ui-field">
                Họ và tên
                <input name="fullName" required autoComplete="off" />
              </label>
              <label className="ui-field">
                Ngày sinh
                <input name="birthDate" type="date" required />
              </label>
            </>
          ) : (
            <>
              <label className="ui-field">
                Hạng GPLX
                <input name="licenseClass" required autoComplete="off" />
              </label>
              <label className="ui-field">
                Ngày cấp
                <input name="issuedOn" type="date" required />
              </label>
            </>
          )}
          <label className="ui-field">
            Ngày hết hạn
            <input name="expiresOn" type="date" required />
          </label>
        </div>
        {!isIdentityCard && (
          <label className="flex min-h-11 cursor-pointer items-center gap-2 text-sm font-semibold">
            <input
              name="automaticOnly"
              type="checkbox"
              className="size-4 shrink-0 accent-accent"
            />{" "}
            GPLX chỉ cho phép lái xe số tự động
          </label>
        )}
        <p className="text-sm text-muted">
          Chọn ảnh rõ nét của hai mặt. Dùng JPEG, PNG hoặc HEIC, tối đa 5 MB mỗi
          ảnh.
        </p>
        <div className="grid gap-4 sm:grid-cols-2">
          <DocumentPhotoField label="Ảnh mặt trước" onSelect={setFront} />
          <DocumentPhotoField label="Ảnh mặt sau" onSelect={setBack} />
        </div>
        {notice ? (
          <NoticeNotification
            message={notice.message}
            tone="error"
            event={notice}
          />
        ) : (
          action.error !== null && (
            <PrivateApiError error={action.error} onSignIn={onSignIn} />
          )
        )}
        <div className="flex flex-wrap gap-2">
          <button type="submit" className="ui-button ui-button-primary">
            {action.working ? "Đang tải ảnh và nộp giấy tờ…" : "Nộp giấy tờ"}
          </button>
          <button type="button" className="ui-button" onClick={onCancel}>
            Đóng biểu mẫu
          </button>
        </div>
        {action.working && (
          <p className="sr-only" role="status">
            Đang tải ảnh và nộp giấy tờ.
          </p>
        )}
      </fieldset>
    </form>
  );
}
