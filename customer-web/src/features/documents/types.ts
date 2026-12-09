import type { components } from "@car-rental/web-shared";

export type DocumentHead = components["schemas"]["DocumentHeadResponse"];
export type DocumentStatus = components["schemas"]["DocumentStatusResponse"];
export type UploadRequest =
  components["schemas"]["CreateDocumentUploadRequest"];
export type DocumentType = UploadRequest["documentType"];
export type DocumentFields = Omit<
  components["schemas"]["SubmitDocumentRequest"],
  "frontUploadCode" | "backUploadCode"
>;

export const documentLabels = {
  IDENTITY_CARD: "Căn cước công dân",
  DRIVER_LICENSE: "Giấy phép lái xe",
} satisfies Record<DocumentType, string>;
