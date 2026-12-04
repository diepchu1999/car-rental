import type { DocumentStatus } from "./types";

type RejectionCode = NonNullable<DocumentStatus["rejectionCode"]>;

/** Câu chữ đã chốt trong BR-130. */
export const rejectionGuidance = {
  ILLEGIBLE:
    "Ảnh bị mờ, loá hoặc bị che. Hãy chụp lại ở nơi đủ sáng, giữ máy thẳng để thấy rõ mọi chữ.",
  MISSING_SIDE: "Còn thiếu ảnh một mặt. Hãy tải đủ cả mặt trước và mặt sau.",
  DATA_MISMATCH:
    "Thông tin bạn nhập chưa khớp với ảnh. Hãy kiểm tra lại số giấy tờ, họ tên và các ngày theo đúng ảnh.",
  EXPIRED: "Giấy tờ đã hết hạn. Hãy nộp giấy tờ còn hạn.",
  HOLDER_MISMATCH:
    "CCCD và giấy phép lái xe không cùng một người. Người thuê phải là người lái xe, hãy nộp giấy tờ của chính bạn.",
  SUSPECTED_FORGERY:
    "Chưa xác minh được giấy tờ này. Hãy chụp trực tiếp bản gốc, không chụp lại bản photo hay ảnh trên màn hình.",
} satisfies Record<RejectionCode, string>;

export function rejectionMessage(code: DocumentStatus["rejectionCode"]) {
  if (code && Object.hasOwn(rejectionGuidance, code))
    return rejectionGuidance[code];
  return "Hãy kiểm tra lại thông tin và ảnh trước khi nộp lại giấy tờ.";
}
