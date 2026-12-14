import { useEffect, useState } from "react";
import { ErrorNotification } from "../../../shared/components/Notification";
import { acceptedDocumentImages, imageContentType } from "../document-image";

function PhotoPreview({
  file,
  contentType,
  label,
}: {
  file: File;
  contentType: string;
  label: string;
}) {
  const [url, setUrl] = useState("");
  const [failed, setFailed] = useState("");

  useEffect(() => {
    const image =
      file.type === contentType
        ? file
        : new Blob([file], { type: contentType });
    const next = URL.createObjectURL(image);
    setUrl(next);
    return () => URL.revokeObjectURL(next);
  }, [file, contentType]);

  return (
    <div className="grid gap-1 text-sm text-muted">
      <span className="wrap-anywhere">{file.name}</span>
      {url && failed === url && (
        <span>
          Trình duyệt chưa xem trước được ảnh này. Bạn vẫn có thể nộp tệp.
        </span>
      )}
      {url && failed !== url && (
        <img
          src={url}
          alt={`Xem trước ${label.toLowerCase()}`}
          onError={() => setFailed(url)}
          className="max-h-40 w-full rounded-lg bg-surface object-contain"
        />
      )}
    </div>
  );
}

export function DocumentPhotoField({
  label,
  onSelect,
}: {
  label: string;
  onSelect: (file: File | null) => void;
}) {
  const [selected, setSelected] = useState<{
    file: File;
    contentType: string;
  }>();
  const [error, setError] = useState<unknown>(null);

  return (
    <div className="grid min-w-0 content-start gap-2">
      <label className="ui-field">
        {label}
        <input
          type="file"
          accept={acceptedDocumentImages}
          required
          aria-invalid={error !== null || undefined}
          className="block file:mr-3 file:rounded-sm file:border-0 file:bg-soft file:px-2 file:py-1 file:text-sm file:font-semibold file:text-accent"
          onChange={(event) => {
            const input = event.currentTarget;
            const file = input.files?.[0];
            setError(null);
            setSelected(undefined);
            onSelect(null);
            if (!file) return;
            try {
              const contentType = imageContentType(file);
              setSelected({ file, contentType });
              onSelect(file);
            } catch (failure) {
              input.value = "";
              input.focus();
              setError(failure);
            }
          }}
        />
      </label>
      {error !== null && <ErrorNotification error={error} />}
      {selected && <PhotoPreview {...selected} label={label} />}
    </div>
  );
}
