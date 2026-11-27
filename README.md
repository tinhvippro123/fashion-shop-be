# Fashion Shop Backend (`fashion-be`) — Đồ án Phát triển Phần mềm Hướng Đối Tượng

Backend RESTful API xây dựng bằng **Java 21 LTS**, **Spring Boot 4**, **Gradle**, **Spring Data JPA**, **Spring Security (JWT)** cho đề tài **Website Quản lý Bán Quần Áo**.

## 1. Điểm nhấn Thiết kế Hướng Đối Tượng (OOP & Design Patterns)

1. **Tính Trừu tượng (`Abstraction`) & Kế thừa (`Inheritance`):**
   - `BaseEntity` (`@MappedSuperclass`): Lớp cơ sở trừu tượng dùng chung `id`, `createdAt`, `updatedAt` cho toàn bộ 16 thực thể nghiệp vụ.
   - `DiscountStrategy`: Interface trừu tượng hóa thuật toán tính khuyến mãi.
2. **Tính Đóng gói chặt chẽ (`Encapsulation` - Rich Domain Model & Khóa `@Setter(AccessLevel.NONE)`):**
   - `ProductVariant`: Khóa setter trực tiếp trên `stock` và `costPrice`, bắt buộc mọi biến động đi qua phương thức nghiệp vụ `importStock(qty, unitCost)` (cộng tồn kho & tính giá vốn bình quân gia quyền), `deductStock(qty)`, `restoreStock(qty)`, `updateCostPrice(cost)`.
   - `Voucher`: Khóa setter trên `usedCount` & `status`, đóng gói kiểm tra điều kiện áp dụng (`validateApplicable`) và vòng đời mã giảm giá (`consumeUsage`, `restoreUsage`, `refreshLifecycleStatus`, `startNow`, `endEarly`, `cancel`).
   - `Order`: Khóa setter trên `status`, `paymentStatus`, `totalAmount` và các mốc thời gian; đóng gói tính toán tổng tiền (`recalculateTotals`), xác nhận thanh toán trực tuyến (`confirmOnlinePayment`) và chuyển trạng thái hợp lệ (`transitionTo`).
   - `StockImport`: Khóa setter trên `totalCost`, tự động cộng dồn qua `addItem()`.
3. **Tính Đa hình (`Polymorphism`), SOLID (SRP, OCP, DIP) & Design Patterns:**
   - **Strategy + Factory Pattern (Chuẩn Open/Closed Principle):**
     - `DiscountStrategy` (`PercentageDiscountStrategy`, `FixedAmountDiscountStrategy`) được tự động đăng ký qua `List<DiscountStrategy>` trong `DiscountStrategyFactory`.
     - `PaymentStrategy` (`CodPaymentStrategy`, `BankTransferPaymentStrategy`, `VnPayPaymentStrategy`) điều phối đa hình qua `PaymentStrategyFactory`.
   - **State Pattern (State Machine):** `OrderStatus` kiểm soát chặt chẽ chuyển đổi trạng thái đơn hàng (`PENDING` → `PROCESSING` → `SHIPPING` → `COMPLETED` / `CANCELLED`).
   - **Composite Pattern:** `Category` tổ chức cây danh mục đa cấp cha – con đệ quy.
   - **Single Responsibility Principle (SRP):** Tách biệt rõ `CatalogService`, `ReviewService`, `VoucherQueryService`, `CatalogMapper` và `ColorHexResolver`.

## 2. Tài khoản Mẫu (Tự động khởi tạo bởi `DataInitializer`)

- **Quản trị viên (`ADMIN`):** `admin@luxe.vn` / `admin123`
- **Khách hàng (`CUSTOMER`):** `khachhang@gmail.com` / `123456`
- **Mã giảm giá đang hoạt động:** `WELCOME50`, `LUXE10`, `VIP200`

## 3. Cách chạy Dự án

### Chạy ngay với H2 File Database (Mặc định - không cần cài đặt thêm):
```powershell
.\gradlew.bat bootRun
```
Server khởi động tại `http://localhost:8080`. Dữ liệu lưu bền vững tại `./data/fashiondb`.

### Chạy với PostgreSQL qua Docker Compose (Tùy chọn):
```powershell
docker compose up -d
.\gradlew.bat bootRun --args="--spring.profiles.active=postgres"
```

### Chạy Bộ Kiểm thử OOP & Tích hợp (JUnit):
```powershell
.\gradlew.bat test
```

