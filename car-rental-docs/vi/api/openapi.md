# Đặc tả OpenAPI

| Method | Path | Điều kiện | Thành công |
|---|---|---|---|
| GET | `/v3/api-docs` | Profile Spring `local` | 200, JSON OpenAPI 3.1 |

Đường dẫn này áp dụng api-guideline §8a và trả tài liệu OpenAPI trực tiếp. Đặc tả liệt kê các
thao tác `/api/v1/**`, kiểu request và response, cùng enum `components.schemas.ErrorCode` lấy
từ mã lỗi backend. Các namespace khách và nhân viên khai báo bearer JWT.

[README](../../../README.md#đặc-tả-openapi-ở-local) hướng dẫn bật profile và cập nhật bản
`car-rental-api/openapi/openapi.json` dùng để sinh kiểu frontend. MVC mặc định không đăng ký
đường dẫn đặc tả.
