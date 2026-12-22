import { useState } from "react";

/** Dùng cùng ràng buộc HTML để báo lỗi bằng popup và đưa focus về ô cần sửa. */
export function useInputValidation() {
  const [issue, setIssue] = useState<{ message: string } | null>(null);

  function check(form: HTMLFormElement) {
    const input = Array.from(
      form.querySelectorAll<HTMLInputElement>("input:invalid"),
    ).find(
      (field) =>
        field.type !== "file" ||
        !field.files?.length ||
        field.validity.customError,
    );
    if (!input) {
      setIssue(null);
      return true;
    }

    const label = input.labels?.[0]?.textContent?.trim();
    const field = label ? `trường “${label}”` : "trường này";
    const message = input.validity.valueMissing
      ? `Vui lòng ${input.type === "file" ? "chọn tệp cho" : "nhập"} ${field}.`
      : `Vui lòng kiểm tra lại ${field}.`;
    setIssue({ message });
    input.focus();
    return false;
  }

  return { check, issue };
}
