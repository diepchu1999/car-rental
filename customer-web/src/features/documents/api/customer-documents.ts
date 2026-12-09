import { ApiClientError, apiData } from "@car-rental/web-shared";
import type { WebServices } from "@car-rental/web-shared";
import { imageContentType } from "../document-image";
import type { DocumentFields, UploadRequest } from "../types";

type Api = WebServices["api"];
export const documentsKey = ["customer", "documents"];

export function listDocuments(api: Api, signal: AbortSignal) {
  return apiData(api.GET("/api/v1/client/documents", { signal }));
}

export class DocumentTransferError extends Error {
  constructor(readonly side: UploadRequest["side"]) {
    super(
      side === "FRONT"
        ? "Tải ảnh mặt trước không thành công. Hãy thử nộp lại."
        : "Tải ảnh mặt sau không thành công. Hãy thử nộp lại.",
    );
  }
}

async function uploadImage(
  api: Api,
  body: UploadRequest,
  file: File,
  contentType: string,
  signal: AbortSignal,
) {
  for (let attempt = 0; attempt < 2; attempt++) {
    const { code, expiresAt, uploadUrl } = await apiData(
      api.POST("/api/v1/client/document-uploads", { body, signal }),
    );
    const expiry = Date.parse(expiresAt ?? "");
    if (!code || !uploadUrl || !Number.isFinite(expiry)) {
      throw new ApiClientError("INTERNAL_ERROR");
    }
    if (Date.now() >= expiry) continue;

    let response: Response;
    try {
      // PUT riêng tới kho ảnh. Không đi qua HTTP client có Bearer của backend.
      const target = new URL(uploadUrl);
      if (
        !["http:", "https:"].includes(target.protocol) ||
        target.username ||
        target.password
      ) {
        throw new Error("Invalid upload target.");
      }
      response = await fetch(target, {
        method: "PUT",
        headers: { "Content-Type": contentType },
        body: file,
        credentials: "omit",
        redirect: "error",
        referrerPolicy: "no-referrer",
        signal,
      });
    } catch {
      signal.throwIfAborted();
      throw new DocumentTransferError(body.side);
    }
    if (response.ok) return code;
    if (response.status !== 403 || Date.now() < expiry) break;
  }
  throw new DocumentTransferError(body.side);
}

/** Nộp hai mã AN đã tải thành công kể cả khi URL PUT đã hết hạn. */
export async function submitDocument(
  api: Api,
  fields: DocumentFields,
  front: File,
  back: File,
  signal: AbortSignal,
) {
  const frontType = imageContentType(front);
  const backType = imageContentType(back);
  const { documentType } = fields;
  const frontUploadCode = await uploadImage(
    api,
    { documentType, side: "FRONT" },
    front,
    frontType,
    signal,
  );
  const backUploadCode = await uploadImage(
    api,
    { documentType, side: "BACK" },
    back,
    backType,
    signal,
  );
  return apiData(
    api.POST("/api/v1/client/documents", {
      body: { ...fields, frontUploadCode, backUploadCode },
      signal,
    }),
  );
}
