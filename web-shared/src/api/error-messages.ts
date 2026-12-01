import type { components } from "./generated/schema.js";

type ErrorCode = components["schemas"]["ErrorCode"];

export const errorMessages = {
  ACCESS_DENIED: "Tài khoản của bạn không có quyền thực hiện thao tác này.",
  ACCOUNT_IDENTITY_CONFLICT: "Số điện thoại này đã gắn với một tài khoản khác.",
  ACCOUNT_IDENTITY_MISMATCH:
    "Thông tin đăng nhập không khớp với tài khoản hiện tại.",
  ACCOUNT_NOT_FOUND: "Không tìm thấy tài khoản.",
  BANK_ACCOUNT_NOT_FOUND: "Bạn chưa đăng ký tài khoản ngân hàng.",
  BANK_ACCOUNT_REQUIRED: "Hãy bổ sung tài khoản ngân hàng trước khi tiếp tục.",
  BOOKING_INVALID_STATUS_TRANSITION:
    "Trạng thái hiện tại của đơn không cho phép thao tác này.",
  BOOKING_NOT_FOUND: "Không tìm thấy đơn thuê.",
  BOOKING_PENDING_PAYMENT_EXISTS: "Bạn đã có một đơn đang chờ trả cọc.",
  BOOKING_WINDOW_VIOLATION:
    "Thời điểm nhận xe nằm ngoài khoảng thời gian cho phép đặt trước.",
  BRANCH_MANAGER_ALREADY_ASSIGNED: "Chi nhánh này đã có quản lý.",
  BRANCH_NOT_FOUND: "Không tìm thấy chi nhánh.",
  CONSENT_REQUIRED:
    "Bạn cần đồng ý điều khoản sử dụng và chính sách dữ liệu cá nhân.",
  DEPOSIT_ALREADY_DECLARED: "Bạn đã báo chuyển cọc cho đơn này.",
  DOCUMENT_IMAGE_INVALID:
    "Ảnh giấy tờ bị lỗi, quá lớn về kích thước hoặc sai định dạng.",
  DOCUMENT_IMAGE_TOO_LARGE: "Dung lượng ảnh giấy tờ vượt giới hạn cho phép.",
  DOCUMENT_NOT_FOUND: "Không tìm thấy hồ sơ giấy tờ.",
  DOCUMENT_REVIEW_CONFLICT:
    "Hồ sơ đã được xử lý hoặc thay thế. Hãy tải lại thông tin.",
  DOCUMENT_UPLOAD_ALREADY_USED:
    "Ảnh đã được dùng cho một hồ sơ. Hãy tải ảnh lên lại.",
  DOCUMENT_UPLOAD_NOT_FOUND: "Không tìm thấy lượt tải ảnh.",
  DOCUMENT_UPLOAD_NOT_READY: "Ảnh chưa được tải lên xong.",
  DRIVER_LICENSE_CLASS_NOT_SUPPORTED:
    "Hạng giấy phép lái xe này chưa được hỗ trợ cho xe thuê.",
  DRIVER_LICENSE_EXPIRES_BEFORE_TRIP_END:
    "Giấy phép lái xe hết hạn trước khi chuyến thuê kết thúc.",
  DRIVER_LICENSE_NOT_SUITABLE_FOR_VEHICLE:
    "Giấy phép lái xe của bạn không phù hợp với xe này.",
  DRIVER_LICENSE_NOT_VERIFIED:
    "Bạn cần nộp giấy phép lái xe và được xác minh trước khi đặt xe.",
  HOLD_EXPIRED: "Chỗ giữ xe đã hết hạn.",
  HOLIDAY_CALENDAR_NOT_DECLARED:
    "Lịch ngày lễ cho thời gian thuê này chưa được công bố.",
  IDEMPOTENCY_KEY_REUSED: "Mã yêu cầu này đã được dùng cho một nội dung khác.",
  IDENTITY_CARD_ALREADY_REGISTERED:
    "Số căn cước này đã được xác minh cho một tài khoản khác.",
  IDENTITY_CARD_EXPIRES_BEFORE_TRIP_END:
    "Căn cước hết hạn trước khi chuyến thuê kết thúc.",
  IDENTITY_CARD_NOT_VERIFIED:
    "Bạn cần nộp căn cước và được xác minh trước khi đặt xe.",
  INTERNAL_ERROR: "Hệ thống gặp lỗi. Vui lòng thử lại sau.",
  INVALID_REQUEST:
    "Thông tin gửi lên còn thiếu hoặc không hợp lệ. Vui lòng kiểm tra lại.",
  OUTSIDE_BRANCH_HOURS:
    "Thời điểm nhận hoặc trả xe nằm ngoài giờ hoạt động của chi nhánh.",
  PAYMENT_OVERRIDE_REASON_REQUIRED:
    "Hãy nhập lý do khi ghi khoản tiền thay kế toán.",
  PAYMENT_TRANSACTION_ALREADY_RECORDED:
    "Giao dịch ngân hàng này đã được ghi nhận.",
  QUOTE_DRIVE_MODE_NOT_SUPPORTED:
    "Chưa hỗ trợ báo giá cho hình thức lái xe này.",
  QUOTE_EXPIRED: "Báo giá đã hết hạn. Hãy yêu cầu báo giá mới.",
  QUOTE_NOT_FOUND: "Không tìm thấy báo giá.",
  QUOTE_PICKUP_METHOD_NOT_SUPPORTED:
    "Chưa hỗ trợ báo giá cho hình thức nhận xe này.",
  QUOTE_RENTAL_TYPE_NOT_SUPPORTED: "Chưa hỗ trợ báo giá cho gói thuê này.",
  REFUND_ALREADY_COMPLETED: "Khoản phải hoàn này đã được đánh dấu hoàn tất.",
  REFUND_NOT_FOUND: "Không tìm thấy khoản phải hoàn.",
  RENTAL_DURATION_TOO_SHORT: "Thời gian thuê ngắn hơn mức tối thiểu của gói.",
  RESERVATION_INVALID_STATUS_TRANSITION:
    "Trạng thái hiện tại của lịch giữ xe không cho phép thao tác này.",
  RESERVATION_NOT_FOUND: "Không tìm thấy lịch giữ xe.",
  SEARCH_DRIVE_MODE_NOT_SUPPORTED:
    "Chưa hỗ trợ tìm xe theo hình thức lái xe này.",
  SEARCH_PICKUP_METHOD_NOT_SUPPORTED:
    "Chưa hỗ trợ tìm xe theo hình thức nhận xe này.",
  SEARCH_RENTAL_TYPE_NOT_SUPPORTED: "Chưa hỗ trợ tìm xe cho gói thuê này.",
  SEARCH_SORT_NOT_SUPPORTED: "Chưa hỗ trợ cách sắp xếp này.",
  STAFF_BRANCH_REQUIRED:
    "Bạn cần được gán chi nhánh để thực hiện thao tác này.",
  STAFF_ROLE_MISMATCH:
    "Vai nhân viên hiện tại không khớp với thông tin gán chi nhánh.",
  STAFF_ROLE_NOT_BRANCH_SCOPED:
    "Vai của nhân viên này không thuộc phạm vi một chi nhánh.",
  UNAUTHENTICATED: "Vui lòng đăng nhập để tiếp tục.",
  VEHICLE_DAILY_RATE_REQUIRED: "Hãy nhập giá ngày trước khi duyệt xe.",
  VEHICLE_DOCUMENT_EXPIRED:
    "Giấy đăng kiểm hoặc bảo hiểm trách nhiệm dân sự đã hết hạn.",
  VEHICLE_DOCUMENT_MISSING:
    "Xe chưa có đủ thông tin đăng kiểm và bảo hiểm trách nhiệm dân sự.",
  VEHICLE_INVALID_DAILY_RATE:
    "Giá ngày phải lớn hơn 0 và là bội số của 1.000 đồng.",
  VEHICLE_INVALID_SEATS: "Số chỗ của xe không hợp lệ.",
  VEHICLE_INVALID_STATUS_TRANSITION:
    "Trạng thái hiện tại của xe không cho phép thao tác này.",
  VEHICLE_NOT_AVAILABLE:
    "Xe vừa được giữ hoặc đặt trong khung giờ này. Hãy chọn xe khác hoặc đổi giờ thuê.",
  VEHICLE_NOT_FOUND: "Không tìm thấy xe.",
  VEHICLE_PLATE_ALREADY_EXISTS: "Biển số này đã có trong danh mục xe.",
} satisfies Record<ErrorCode, string>;

export function messageForErrorCode(code: string): string {
  return Object.hasOwn(errorMessages, code)
    ? errorMessages[code as ErrorCode]
    : errorMessages.INTERNAL_ERROR;
}
