import type { WebServices } from "@car-rental/web-shared";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import type { FormEvent } from "react";
import { useFormAction } from "../../../lib/use-form-action";
import { NoticeNotification } from "../../../shared/components/Notification";
import { PrivateApiError } from "../../../shared/components/PrivateApiError";
import {
  ProfilePage,
  ProfileSectionHeading,
} from "../../../shared/components/ProfilePage";
import { useInputValidation } from "../../../shared/components/useInputValidation";
import {
  bankAccountKey,
  readBankAccount,
  updateBankAccount,
} from "../api/customer-bank-account";
import type {
  BankAccount,
  BankAccountInput,
} from "../api/customer-bank-account";

const bankFields = {
  bankCode: "Mã ngân hàng",
  accountNumber: "Số tài khoản",
  accountHolder: "Chủ tài khoản",
} satisfies Record<keyof BankAccountInput, string>;
const fieldNames = Object.keys(bankFields) as (keyof BankAccountInput)[];

function BankAccountForm({
  current,
  onSave,
  onSignIn,
  onCancel,
}: {
  current: BankAccount | null;
  onSave: (input: BankAccountInput, signal: AbortSignal) => Promise<void>;
  onSignIn: () => void;
  onCancel: () => void;
}) {
  const action = useFormAction();
  const validation = useInputValidation();

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!validation.check(event.currentTarget)) return;
    const fields = new FormData(event.currentTarget);
    const input = {
      bankCode: String(fields.get("bankCode") ?? ""),
      accountNumber: String(fields.get("accountNumber") ?? ""),
      accountHolder: String(fields.get("accountHolder") ?? ""),
    } satisfies BankAccountInput;
    void action.run((signal) => onSave(input, signal));
  }

  return (
    <form
      className="mt-6 border-t border-line pt-5"
      onSubmit={save}
      autoComplete="off"
      noValidate
    >
      <fieldset disabled={action.working} className="grid min-w-0 gap-4">
        <div className="grid gap-4 sm:grid-cols-2">
          {fieldNames.map((key) => (
            <label className="ui-field last:col-span-full" key={key}>
              {bankFields[key]}
              <input
                name={key}
                defaultValue={current?.[key] ?? ""}
                autoComplete="off"
                spellCheck={false}
                required
              />
            </label>
          ))}
        </div>
        {validation.issue ? (
          <NoticeNotification
            message={validation.issue.message}
            tone="error"
            event={validation.issue}
          />
        ) : (
          action.error !== null && (
            <PrivateApiError error={action.error} onSignIn={onSignIn} />
          )
        )}
        <div className="flex flex-wrap gap-2">
          <button type="submit" className="ui-button ui-button-primary">
            {action.working ? "Đang lưu…" : "Lưu tài khoản"}
          </button>
          <button type="button" className="ui-button" onClick={onCancel}>
            Huỷ
          </button>
        </div>
      </fieldset>
    </form>
  );
}

/** Khách xem và thay thế tài khoản dùng khi hoàn tiền (BR-214). */
export function BankAccountPage({
  api,
  onSignIn,
}: {
  api: WebServices["api"];
  onSignIn: () => void;
}) {
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState(false);
  const [saved, setSaved] = useState(false);
  const account = useQuery({
    queryKey: bankAccountKey,
    queryFn: ({ signal }) => readBankAccount(api, signal),
    gcTime: 0,
    retry: false,
  });

  async function save(input: BankAccountInput, signal: AbortSignal) {
    const value = await updateBankAccount(api, input, signal);
    await queryClient.cancelQueries({ queryKey: bankAccountKey });
    signal.throwIfAborted();
    queryClient.setQueryData(bankAccountKey, value);
    setEditing(false);
    setSaved(true);
  }

  return (
    <ProfilePage
      title="Tài khoản ngân hàng"
      description="Khoản hoàn tiền sẽ chuyển về tài khoản đã đăng ký."
    >
      <section className="profile-section" aria-labelledby="bank-details">
        <ProfileSectionHeading
          icon="bank"
          title="Tài khoản nhận tiền hoàn"
          id="bank-details"
        />
        {account.isPending && (
          <p className="mt-5" role="status">
            Đang tải tài khoản ngân hàng…
          </p>
        )}
        {saved && (
          <NoticeNotification
            message="Đã lưu tài khoản ngân hàng."
            tone="success"
          />
        )}
        {account.isError && (
          <PrivateApiError
            error={account.error}
            onSignIn={onSignIn}
            onRetry={() => void account.refetch()}
          />
        )}
        {account.data !== undefined &&
          (editing ? (
            <BankAccountForm
              current={account.data}
              onSave={save}
              onSignIn={onSignIn}
              onCancel={() => setEditing(false)}
            />
          ) : (
            <>
              {account.data === null ? (
                <p className="mt-5 text-muted">
                  Bạn chưa đăng ký tài khoản ngân hàng.
                </p>
              ) : (
                <dl className="profile-fields profile-bank">
                  {fieldNames.map((key) => (
                    <div key={key}>
                      <dt>{bankFields[key]}</dt>
                      <dd>{account.data?.[key] ?? "Chưa có"}</dd>
                    </div>
                  ))}
                </dl>
              )}
              <button
                type="button"
                className="ui-button ui-button-primary mt-6"
                onClick={() => {
                  setSaved(false);
                  setEditing(true);
                }}
              >
                {account.data === null
                  ? "Đăng ký tài khoản"
                  : "Cập nhật tài khoản"}
              </button>
            </>
          ))}
      </section>
    </ProfilePage>
  );
}
