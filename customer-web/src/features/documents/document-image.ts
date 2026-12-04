import { ApiClientError } from "@car-rental/web-shared";

export const acceptedDocumentImages =
  "image/jpeg,image/png,image/heic,.jpg,.jpeg,.png,.heic";
const maxBytes = 5_000_000;
const acceptedTypes = new Set(["image/jpeg", "image/png", "image/heic"]);

/** Báo sớm về định dạng và byte. Backend kiểm nội dung ảnh và kích thước pixel. */
export function imageContentType(file: File) {
  if (file.size > maxBytes)
    throw new ApiClientError("DOCUMENT_IMAGE_TOO_LARGE");
  if (!file.size) throw new ApiClientError("DOCUMENT_IMAGE_INVALID");
  const type = file.type.toLowerCase();
  if (acceptedTypes.has(type)) return type;
  if (type === "image/heif" && /\.heic$/i.test(file.name)) return "image/heic";

  // Một số trình duyệt không điền MIME khi người dùng chọn tệp HEIC.
  if (!type || type === "application/octet-stream") {
    if (/\.heic$/i.test(file.name)) return "image/heic";
    if (/\.jpe?g$/i.test(file.name)) return "image/jpeg";
    if (/\.png$/i.test(file.name)) return "image/png";
  }
  throw new ApiClientError("DOCUMENT_IMAGE_INVALID");
}
