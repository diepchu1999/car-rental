import { useState } from "react";

type VehiclePhotoProps = {
  alt: string;
  src?: string;
  mode?: "list" | "detail";
};

/** Khung ảnh xe giữ tỷ lệ nếu xe chưa có ảnh hoặc ảnh tải lỗi (BR-019). */
export function VehiclePhoto({ alt, src, mode = "list" }: VehiclePhotoProps) {
  const [failedSource, setFailedSource] = useState<string>();
  const aspect = mode === "detail" ? "aspect-video" : "aspect-[4/3]";

  return (
    <div
      className={`${aspect} flex w-full items-center justify-center overflow-hidden rounded-lg bg-placeholder-bg text-placeholder-ink`}
    >
      {src && src !== failedSource ? (
        <img
          src={src}
          alt={alt}
          className="size-full object-cover"
          loading="lazy"
          onError={() => setFailedSource(src)}
        />
      ) : (
        <div className="flex min-w-0 flex-col items-center justify-center gap-1 px-1 text-center text-xs leading-tight wrap-anywhere">
          <svg
            aria-hidden="true"
            viewBox="0 0 24 24"
            width="24"
            height="24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M3 12l2-5a2 2 0 0 1 2-1h10a2 2 0 0 1 2 1l2 5M5 12h14a2 2 0 0 1 2 2v3H3v-3a2 2 0 0 1 2-2Zm0 5v2m14-2v2" />
            <path d="M7 14.5h1m8 0h1" />
          </svg>
          Chưa có ảnh
        </div>
      )}
    </div>
  );
}
