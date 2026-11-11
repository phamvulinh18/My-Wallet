# Cấu trúc thư mục và quy tắc tổ chức mã nguồn

Tài liệu này giải thích vai trò của từng thư mục trong kho mã nguồn **My Wallet**, quy ước đặt tên package Java và cách tổ chức module cho Android lẫn Backend.

---

## 1. Cấu trúc cấp gốc (`my-wallet/`)

| Thư mục / Tệp | Vai trò |
|---|---|
| `android-app/` | Dự án Android Studio sử dụng Java, Gradle Wrapper, kiến trúc MVVM và Retrofit. |
| `backend/` | Dự án Spring Boot sử dụng Java 21, Maven Wrapper, cung cấp cả RESTful API và Admin Web (Thymeleaf). |
| `database/` | Chứa script SQL tham chiếu (`schema/`), dữ liệu mẫu (`seed/`) và sơ đồ ERD (`diagrams/`). |
| `docs/` | Bộ tài liệu kỹ thuật hướng dẫn cài đặt, cấu hình, database, API và quy trình phát triển. |
| `.env.example` | Khai báo mẫu các biến môi trường cần thiết để chạy dự án. |
| `.gitignore` | Loại trừ tệp build, `.env`, `local.properties` và file cấu hình cá nhân khỏi Git. |
| `README.md` | Tổng quan về dự án và liên kết nhanh tới tài liệu chi tiết. |

---

## 2. Cấu trúc Android App (`android-app/`)

Package gốc: **`com.mywallet`** (thư mục `android-app/app/src/main/java/com/mywallet/`).

### 2.1. Các package dùng chung theo tầng (MVVM + Network)
| Package | Vai trò |
|---|---|
| `activities/` | Các Activity khung chính / điều hướng cấp cao (hiện có `MainActivity.java`). |
| `fragments/` | Các Fragment dùng chung giữa nhiều màn hình. |
| `adapters/` | RecyclerView Adapter, ViewPager Adapter dùng chung. |
| `models/` | Các lớp dữ liệu / DTO ánh xạ JSON từ API (request/response models). |
| `network/` | Cấu hình Retrofit, OkHttp Client, Interceptor gắn JWT và các interface ApiService. |
| `repositories/` | Trung gian lấy dữ liệu từ `network/` để cung cấp cho `viewmodels/`. |
| `viewmodels/` | Các lớp `ViewModel` dùng chung hoặc chia sẻ trạng thái giữa các màn hình. |
| `utils/` | Hàm tiện ích (định dạng tiền tệ, ngày giờ, xử lý token, validate đầu vào, hằng số). |

### 2.2. Các package theo tính năng (`features/`)
Mỗi tính năng có thể chứa Activity/Fragment, Adapter, ViewModel cục bộ tương ứng với chức năng người dùng:

- `features/auth/` — Đăng ký, đăng nhập, đăng xuất.
- `features/dashboard/` — Màn hình tổng quan số dư và thu chi gần đây.
- `features/profile/` — Quản lý thông tin cá nhân và ảnh đại diện.
- `features/wallets/` — Quản lý ví và lựa chọn tiền tệ.
- `features/categories/` — Quản lý danh mục thu chi cá nhân và danh mục hệ thống.
- `features/transactions/` — Giao dịch thu, chi, chuyển tiền và ảnh hóa đơn.
- `features/budgets/` — Thiết lập và theo dõi ngân sách.
- `features/reports/` — Thống kê và báo cáo thu chi.
- `features/notifications/` — Danh sách thông báo.
- `features/reviews/` — Gửi đánh giá ứng dụng.

### 2.3. Tài nguyên giao diện (`app/src/main/res/`)
- `layout/` — Giao diện XML cho Activity, Fragment, item danh sách.
- `drawable/` — Vector icon, shape, selector.
- `mipmap/` — Icon ứng dụng theo mật độ màn hình.
- `values/` — `strings.xml`, `colors.xml`, `themes.xml`.
- `menu/` — Menu điều hướng (BottomNavigationView, Toolbar menu).

---

## 3. Cấu trúc Backend (`backend/`)

Package gốc: **`com.mywallet`** (thư mục `backend/src/main/java/com/mywallet/`).

### 3.1. Thành phần nền tảng
| Package / File | Vai trò |
|---|---|
| `MyWalletApplication.java` | Điểm khởi chạy chính (`@SpringBootApplication`). |
| `config/` | Cấu hình hệ thống (CORS, OpenAPI/WebMVC, PasswordEncoder, Auditing, Storage...). |
| `security/` | Cấu hình `SecurityFilterChain`, bộ lọc JWT, xử lý `UserDetailsService`, điểm chặn 401/403. |
| `common/` | Lớp phản hồi API chuẩn (`ApiResponse`), exception dùng chung, `GlobalExceptionHandler`, tiện ích chung. |

### 3.2. Các module nghiệp vụ API (`modules/`)
Mỗi module trong `com.mywallet.modules.<ten_module>` được tổ chức nhất quán theo các lớp:
- `controller/` — REST Controller nhận request từ `/api/v1/...`.
- `service/` — Xử lý logic nghiệp vụ và transaction.
- `repository/` — Interface kế thừa `JpaRepository`.
- `entity/` — JPA Entity ánh xạ tới bảng trong `my_wallet_db`.
- `dto/` — Request/Response DTO tách biệt khỏi Entity để tránh lộ dữ liệu nội bộ.

Danh sách module:
- `modules/auth/` — Đăng ký, đăng nhập, đăng xuất, làm mới JWT.
- `modules/users/` — Hồ sơ cá nhân, đổi mật khẩu, avatar (`NguoiDung`).
- `modules/currencies/` — Tiền tệ (`TienTe`).
- `modules/wallets/` — Ví tiền (`ViTien`).
- `modules/categories/` — Danh mục thu chi (`DanhMuc`).
- `modules/transactions/` — Giao dịch thu/chi/chuyển tiền (`GiaoDich`).
- `modules/transactionimages/` — Ảnh chứng từ giao dịch (`HinhAnhGiaoDich`).
- `modules/budgets/` — Ngân sách (`NganSach`).
- `modules/reports/` — Tổng hợp báo cáo và thống kê.
- `modules/notifications/` — Thông báo người dùng (`ThongBao`).
- `modules/reviews/` — Đánh giá ứng dụng (`DanhGiaUngDung`).

### 3.3. Phân hệ Admin Web (`admin/`)
- `admin/controller/` — Spring MVC Controller phục vụ trang quản trị Thymeleaf (`/admin/**`).
- `admin/service/` — Nghiệp vụ tổng hợp dành cho Dashboard, quản lý người dùng, danh mục hệ thống, tiền tệ và phản hồi đánh giá.

### 3.4. Tài nguyên Backend (`backend/src/main/resources/`)
- `application.yml` — Cấu hình Spring Boot, DataSource, JPA, Flyway, Thymeleaf và JWT.
- `templates/admin/` — File HTML Thymeleaf cho giao diện quản trị.
- `static/css/`, `static/js/`, `static/images/` — Tài nguyên tĩnh phục vụ trang Admin.
- `db/migration/` — Chứa các script Flyway (`V1__...sql`, `V2__...sql`).

---

## 4. Quy tắc đặt tên Package và Class

- **Package:** toàn bộ chữ thường, không dùng dấu gạch dưới (ví dụ: `com.mywallet.modules.transactionimages`).
- **Class / Interface:** `PascalCase` (ví dụ: `WalletController`, `WalletService`, `WalletRepository`, `WalletResponse`).
- **Phương thức / Biến:** `camelCase`.
- **Layout XML Android:** `snake_case` kèm tiền tố phân loại (`activity_main.xml`, `fragment_dashboard.xml`, `item_transaction.xml`).
- **Hằng số:** `UPPER_SNAKE_CASE`.

