# Quy ước REST API và xác thực JWT

Tài liệu này quy định chuẩn thiết kế **RESTful API** cho hệ thống **My Wallet** giữa **Android App (Retrofit)** và **Backend (Spring Boot)**.

> **Trạng thái hiện tại:** Mới thống nhất quy ước chung. Chưa triển khai các Controller / Endpoint nghiệp vụ thực tế.

---

## 1. Quy ước đường dẫn (Base URL & Versioning)

- **Base URL cục bộ (Backend):** `http://localhost:8080/api/v1`
- **Base URL trên Android Emulator:** `http://10.0.2.2:8080/api/v1/`
- **Định dạng tài nguyên:** dùng danh từ số nhiều, chữ thường, phân tách bằng dấu gạch ngang nếu cần (`kebab-case`).
- **Tách biệt với Admin Web:**
  - `/api/v1/**`: các endpoint REST API trả về JSON cho ứng dụng di động (xác thực Stateless bằng JWT).
  - `/admin/**`: các đường dẫn giao diện web Thymeleaf dành cho quản trị viên (bảo vệ bởi Spring Security).

### Nhóm endpoint dự kiến theo module
| Module | Tiền tố đường dẫn dự kiến |
|---|---|
| Xác thực (`auth`) | `/api/v1/auth/**` |
| Người dùng (`users`) | `/api/v1/users/**` |
| Tiền tệ (`currencies`) | `/api/v1/currencies/**` |
| Ví tiền (`wallets`) | `/api/v1/wallets/**` |
| Danh mục (`categories`) | `/api/v1/categories/**` |
| Giao dịch (`transactions`) | `/api/v1/transactions/**` |
| Hình ảnh giao dịch (`transactionimages`) | `/api/v1/transactions/{transactionId}/images/**` |
| Ngân sách (`budgets`) | `/api/v1/budgets/**` |
| Thống kê & báo cáo (`reports`) | `/api/v1/reports/**` |
| Thông báo (`notifications`) | `/api/v1/notifications/**` |
| Đánh giá ứng dụng (`reviews`) | `/api/v1/reviews/**` |

---

## 2. Xác thực và phân quyền bằng JWT

1. **Đăng nhập / Đăng ký:** Client gửi thông tin xác thực tới nhóm `/api/v1/auth/**` (public, không yêu cầu JWT).
2. **Phản hồi token:** Backend trả về `accessToken` và `refreshToken` cùng thời gian hết hạn (`expiresIn`).
3. **Gửi token ở các request được bảo vệ:**
   ```http
   Authorization: Bearer <accessToken>
   ```
4. **Cấu hình Spring Security cho API:**
   - Chế độ `SessionCreationPolicy.STATELESS` cho `/api/v1/**`.
   - Bộ lọc JWT kiểm tra chữ ký (`JWT_SECRET`), thời hạn token (`exp`), và trạng thái tài khoản trước khi nạp `Authentication` vào `SecurityContext`.
5. **Lưu trữ token phía Android:**
   - Không lưu mật khẩu người dùng dạng plaintext.
   - Lưu token an toàn trong bộ nhớ bảo mật thiết bị (ví dụ EncryptedSharedPreferences / Android Keystore) và tự động đính kèm thông qua OkHttp Interceptor của Retrofit.

---

## 3. Cấu trúc JSON thống nhất

Tất cả API sử dụng `Content-Type: application/json; charset=UTF-8` (trừ upload ảnh sử dụng `multipart/form-data`).
Đặt tên trường JSON theo chuẩn **`camelCase`**, thời gian chuẩn **ISO-8601** (ví dụ `2026-11-11T09:00:00Z` hoặc `yyyy-MM-dd'T'HH:mm:ss`).

### 3.1. Phản hồi thành công (đối tượng đơn hoặc danh sách)
```json
{
  "success": true,
  "message": "Thành công",
  "data": {},
  "timestamp": "2026-11-11T09:00:00+07:00"
}
```

### 3.2. Phản hồi phân trang (danh sách giao dịch, thông báo...)
```json
{
  "success": true,
  "message": "Lấy danh sách thành công",
  "data": {
    "items": [],
    "page": 0,
    "size": 20,
    "totalElements": 0,
    "totalPages": 0
  },
  "timestamp": "2026-11-11T09:00:00+07:00"
}
```

### 3.3. Phản hồi lỗi (kèm chi tiết validation nếu có)
```json
{
  "success": false,
  "errorCode": "VALIDATION_ERROR",
  "message": "Dữ liệu đầu vào không hợp lệ",
  "errors": {
    "amount": "Số tiền phải lớn hơn 0"
  },
  "timestamp": "2026-11-11T09:00:00+07:00"
}
```

---

## 4. Quy ước mã trạng thái HTTP

| Mã HTTP | Ý nghĩa | Trường hợp sử dụng |
|---|---|---|
| `200 OK` | Thành công | Lấy dữ liệu (`GET`), cập nhật (`PUT`/`PATCH`), đăng nhập thành công. |
| `201 Created` | Tạo mới thành công | Đăng ký tài khoản, tạo ví, giao dịch, danh mục, ngân sách, đánh giá. |
| `204 No Content` | Thành công, không trả body | Xóa tài nguyên (`DELETE`) khi không cần payload trả về. |
| `400 Bad Request` | Yêu cầu không hợp lệ | Lỗi Bean Validation (`@Valid`), sai định dạng JSON hoặc vi phạm ràng buộc nghiệp vụ cơ bản (ví dụ số dư không đủ). |
| `401 Unauthorized` | Chưa xác thực | Thiếu JWT, token sai chữ ký hoặc token hết hạn. |
| `403 Forbidden` | Không có quyền | Truy cập tài nguyên của người dùng khác hoặc endpoint dành riêng cho Admin. |
| `404 Not Found` | Không tìm thấy | ID ví, danh mục, giao dịch hoặc người dùng không tồn tại. |
| `409 Conflict` | Xung đột dữ liệu | Trùng email/tên đăng nhập hoặc xung đột dữ liệu duy nhất. |
| `500 Internal Server Error` | Lỗi hệ thống | Lỗi ngoại lệ chưa xử lý từ phía máy chủ (ẩn stacktrace với client). |

