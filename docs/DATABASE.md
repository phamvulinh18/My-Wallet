# Thiết kế và thiết lập cơ sở dữ liệu

Hệ thống **My Wallet** sử dụng **MySQL** với cơ sở dữ liệu có tên:

```text
my_wallet_db
```

> **Giai đoạn hiện tại:** Mới khởi tạo cấu trúc thư mục chứa tài liệu schema, migration và dữ liệu mẫu (`database/schema/`, `database/seed/`, `database/diagrams/` và `backend/src/main/resources/db/migration/`). Chưa tạo file SQL chi tiết hay bảng dữ liệu thực tế.

---

## 1. Danh sách 9 bảng và mục đích

Thiết kế hệ thống gồm đúng **9 bảng** đã thống nhất:

| STT | Tên bảng | Mục đích |
|---|---|---|
| 1 | `NguoiDung` | Lưu thông tin tài khoản người dùng và quản trị viên (thông tin cá nhân, avatar, thông tin đăng nhập, phân quyền, trạng thái). |
| 2 | `TienTe` | Quản lý danh sách các loại tiền tệ hệ thống hỗ trợ (mã tiền tệ, tên, ký hiệu, tỷ giá/chuẩn quy đổi). |
| 3 | `ViTien` | Lưu các ví tiền thuộc sở hữu của người dùng (tiền mặt, tài khoản ngân hàng, ví điện tử...), gắn với một loại tiền tệ và số dư. |
| 4 | `DanhMuc` | Lưu danh mục thu và chi (bao gồm danh mục hệ thống mặc định do Admin quản lý và danh mục cá nhân của người dùng). |
| 5 | `GiaoDich` | Ghi nhận các giao dịch tài chính: thu nhập, chi tiêu và chuyển tiền giữa các ví của người dùng. |
| 6 | `HinhAnhGiaoDich` | Lưu thông tin hình ảnh hóa đơn, biên lai hoặc chứng từ đính kèm cho từng giao dịch. |
| 7 | `NganSach` | Thiết lập ngân sách / hạn mức chi tiêu theo danh mục và khoảng thời gian cho người dùng. |
| 8 | `ThongBao` | Lưu thông báo gửi tới người dùng (cảnh báo ngân sách, thông báo hệ thống, trạng thái đọc). |
| 9 | `DanhGiaUngDung` | Lưu đánh giá, mức độ hài lòng của người dùng về ứng dụng và phản hồi từ quản trị viên. |

> Không bổ sung các bảng ngoài phạm vi như khoản vay, đầu tư hay tiết kiệm.

---

## 2. Các quan hệ khóa ngoại (Foreign Keys)

Các liên kết chính giữa 9 bảng tuân theo thiết kế đã thống nhất:

- **`ViTien`**
  - Tham chiếu **`NguoiDung`**: mỗi ví thuộc về một người dùng.
  - Tham chiếu **`TienTe`**: mỗi ví sử dụng một đơn vị tiền tệ.
- **`DanhMuc`**
  - Tham chiếu **`NguoiDung`** (tùy chọn / nullable đối với danh mục mặc định của hệ thống; gắn `NguoiDung` đối với danh mục riêng do người dùng tạo).
- **`GiaoDich`**
  - Tham chiếu **`NguoiDung`**: xác định người thực hiện giao dịch.
  - Tham chiếu **`ViTien`**: liên kết tới ví thực hiện giao dịch (và ví đích trong trường hợp giao dịch chuyển tiền).
  - Tham chiếu **`DanhMuc`**: phân loại danh mục thu/chi của giao dịch (có thể null hoặc danh mục chuyên biệt đối với giao dịch chuyển tiền theo thiết kế đã thống nhất).
- **`HinhAnhGiaoDich`**
  - Tham chiếu **`GiaoDich`**: một giao dịch có thể đính kèm nhiều hình ảnh hóa đơn.
- **`NganSach`**
  - Tham chiếu **`NguoiDung`**: ngân sách thuộc về người dùng nào.
  - Tham chiếu **`DanhMuc`**: ngân sách áp dụng cho danh mục chi tiêu nào.
- **`ThongBao`**
  - Tham chiếu **`NguoiDung`**: thông báo gửi tới người dùng nào.
- **`DanhGiaUngDung`**
  - Tham chiếu **`NguoiDung`**: người dùng gửi đánh giá ứng dụng.

---

## 3. Hướng dẫn tạo database `my_wallet_db`

### Cách 1: Dùng MySQL Workbench
1. Mở **MySQL Workbench** và kết nối tới MySQL Server (`localhost:3306`).
2. Mở tab **Query** mới và chạy câu lệnh:
   ```sql
   CREATE DATABASE IF NOT EXISTS my_wallet_db
     CHARACTER SET utf8mb4
     COLLATE utf8mb4_unicode_ci;
   ```
3. (Khuyến nghị) Tạo tài khoản riêng cho ứng dụng thay vì dùng `root`:
   ```sql
   CREATE USER IF NOT EXISTS 'mywallet_user'@'localhost' IDENTIFIED BY 'your_strong_password';
   GRANT ALL PRIVILEGES ON my_wallet_db.* TO 'mywallet_user'@'localhost';
   FLUSH PRIVILEGES;
   ```

### Cách 2: Dùng dòng lệnh MySQL CLI
```powershell
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS my_wallet_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

---

## 4. Hướng dẫn chạy Migration (Flyway)

Backend sử dụng **Flyway** (`spring-boot-starter-flyway` và `flyway-mysql`) để quản lý phiên bản schema một cách nhất quán.

1. Các script migration được đặt tại:
   `backend/src/main/resources/db/migration/`
2. Quy ước đặt tên file migration của Flyway:
   - `V1__init_schema.sql` — Tạo 9 bảng và các khóa ngoại ban đầu.
   - `V2__seed_initial_data.sql` — Dữ liệu khởi tạo (tiền tệ mặc định, danh mục hệ thống...).
   - Lưu ý dấu gạch dưới **kép** (`__`) giữa số phiên bản và mô tả.
3. Khi chạy ứng dụng Spring Boot (`.\mvnw.cmd spring-boot:run`), Flyway sẽ tự động kiểm tra bảng lịch sử `flyway_schema_history` trong `my_wallet_db` và thực thi các file migration mới theo đúng thứ tự.
4. Trong `application.yml`, Hibernate sử dụng `ddl-auto: validate` để đảm bảo Entity Java luôn khớp với bảng do Flyway tạo ra.

> Ngoài ra, thư mục `database/schema/`, `database/seed/` và `database/diagrams/` dùng để lưu bản SQL tham chiếu, dữ liệu mẫu và sơ đồ ERD phục vụ thiết kế & báo cáo.

---

## 5. Cách kiểm tra kết nối MySQL

### Kiểm tra bằng MySQL Workbench
- Trong màn hình **Manage Server Connections** -> chọn kết nối -> nhấn **Test Connection**.
- Kiểm tra sự tồn tại của schema `my_wallet_db` ở thanh điều hướng bên trái (**Schemas**).

### Kiểm tra bằng PowerShell / CLI
1. Kiểm tra cổng `3306` đang mở:
   ```powershell
   Test-NetConnection -ComputerName localhost -Port 3306
   ```
2. Kiểm tra đăng nhập và danh sách database:
   ```powershell
   mysql -u root -p -e "SHOW DATABASES LIKE 'my_wallet_db';"
   ```
3. Kiểm tra trạng thái Windows Service MySQL:
   ```powershell
   Get-Service *mysql*
   ```

