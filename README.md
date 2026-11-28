# Fashion Shop Backend (`fashion-be`) — Đồ án Phát triển Phần mềm Hướng Đối Tượng

Backend RESTful API xây dựng bằng **Java 21 LTS**, **Spring Boot 4.0.8**, **Gradle**, **Spring Data JPA**, **Spring Security (JWT)** cho đề tài **Website Quản lý Bán Quần Áo (`LUXE Fashion`)**.

> 📐 **Tài liệu Báo cáo Thiết kế OOP & Bộ Sơ đồ UML (Use Case, Class, Sequence, State):** Xem chi tiết tại [`docs/BAO_CAO_THIET_KE_OOP_VA_UML.md`](./docs/BAO_CAO_THIET_KE_OOP_VA_UML.md).

## 1. Điểm nhấn Thiết kế Hướng Đối Tượng (OOP, SOLID & Design Patterns)

1. **Tính Trừu tượng (`Abstraction`) & Kế thừa (`Inheritance`):**
   - `BaseEntity` (`@MappedSuperclass`): Lớp cơ sở trừu tượng dùng chung `id`, `createdAt`, `updatedAt` và vòng đời JPA cho toàn bộ **21 thực thể nghiệp vụ (`@Entity`)**.
   - Cây ngoại lệ miền nghiệp vụ kế thừa từ `abstract class DomainException` (`BusinessException`, `ResourceNotFoundException`, `ForbiddenException`, `UnauthorizedException`) độc lập hoàn toàn với HTTP/Spring Web.
   - `DiscountStrategy` & `PaymentStrategy`: Interface trừu tượng hóa các họ thuật toán tính khuyến mãi và khởi tạo thanh toán.
2. **Tính Đóng gói chặt chẽ (`Encapsulation` - Rich Domain Model & GRASP Information Expert):**
   - Toàn bộ **21/21 thực thể `@Entity`** đều khóa constructor công khai (`@NoArgsConstructor(access = PROTECTED)` cho JPA + `@Builder` kiểm tra bất biến chặn số lượng/giá/tiền âm) và trả về `Collections.unmodifiableList(...)` cho các danh sách `@OneToMany`.
   - `OrderItem` & `StockImportItem`: Đóng vai trò **Immutable Snapshot** (không phơi bày bất kỳ `public setter` nào sau khi khởi tạo, chỉ gắn liên kết cha qua phương thức package-private `assignToOrder` / `assignToStockImport`).
   - `Product`: Khóa toàn bộ setter công khai; tự kiểm tra điều kiện đủ để đăng bán (`validateReadyForSale`), tự tính chiết khấu (`applyDiscount`) dùng chung cho cả `Product` và `ProductVariant`.
   - `ProductVariant`: Khóa toàn bộ setter công khai; tự kiểm tra trạng thái đang kinh doanh (`ensureAvailableForSale`) trước khi trừ tồn kho (`deductStock`), tính giá vốn bình quân gia quyền khi nhập kho (`importStock`), hoàn kho (`restoreStock`) và tự tính giá bán thực tế `getEffectivePrice()`.
   - `Category`: Khóa setter công khai, đóng gói cấu trúc cây đệ quy (`addChild`, `assignParent` chặn tạo vòng lặp phân cấp, `collectSubtreeIds`, `belongsToRoot`).
   - `Order`: Đóng gói tính toán tổng tiền (`recalculateTotals`), xác nhận thanh toán trực tuyến (`confirmOnlinePayment`) và chuyển trạng thái (`transitionTo`).
   - `Voucher`, `Review`, `User`, `ContactMessage`, `StockImport`: Tự bảo vệ bất biến nội tại (số sao `1..5` cả khi tạo lẫn cập nhật qua `updateContent`, ngày kết thúc sau ngày bắt đầu, trần giảm `% <= 100`, độ tuổi `13..100`), kiểm tra điều kiện áp dụng (`validateApplicable`, `isUsableAt`), phản hồi (`reply`) và cộng dồn tổng chi phí (`addItem`).
3. **Tính Đa hình (`Polymorphism`), SOLID & Design Patterns (Tận dụng Idiomatic Java 21 & Spring Boot):**
   - **Strategy + Factory Pattern (Chuẩn OCP & DIP):**
     - `DiscountStrategy` (`PercentageDiscountStrategy`, `FixedAmountDiscountStrategy`) tự động đăng ký qua `List<DiscountStrategy>` trong `DiscountStrategyFactory`.
     - `PaymentStrategy` (`CodPaymentStrategy`, `BankTransferPaymentStrategy`, `VnPayPaymentStrategy`) điều phối đa hình qua `PaymentStrategyFactory`, trả về Java `record PaymentInitResult` thay vì `null`; `VnPayPaymentStrategy` phụ thuộc cổng trừu tượng `VnPayUrlGenerator` (chuẩn DIP), còn `PaymentMethod` đóng gói nhãn hiển thị và cờ trả trước trực tuyến (chuẩn OCP).
   - **State Pattern (Đa hình trên Java `enum`):** `OrderStatus` override hành vi `allowedNextStatuses()` và `applyEntryEffects(...)` ngay trên từng hằng trạng thái (`PENDING` → `PROCESSING` → `SHIPPING` → `COMPLETED` / `CANCELLED`) thông qua capability interface nội bộ `StateTransitionTarget`, khóa kín không cho phép bên ngoài lách qua `Order.transitionTo(...)`.
   - **Observer Pattern (Spring `ApplicationEventPublisher` + `@EventListener`):** Phát sự kiện `record OrderStatusChangedEvent` cả khi Admin chuyển trạng thái (`OrderService`) lẫn khi cổng VNPay xác nhận thanh toán trực tuyến (`PaymentService`), để `NotificationService` (thông báo in-app) và `EmailService` (gửi email hoàn tất đơn) lắng nghe độc lập.
   - **Composite Pattern:** `Category` đóng gói cấu trúc cây danh mục đa cấp kèm các phép duyệt đệ quy `collectSubtreeIds()` và `belongsToRoot(slug)`.
   - **Single Responsibility Principle (SRP) & GRASP Information Expert:** Phân tách rõ `CatalogService`, `CategoryService`, `AttributeService`, `AdminProductService`, `AdminVoucherService`, `AdminCustomerService`, `ReviewService`, `VoucherQueryService`, `CatalogMapper`, `OrderService` và `OrderMapper`; các thực thể dòng chi tiết (`OrderItem`, `StockImportItem`, `CartItem`) và `CustomerTier` tự tính toán thành tiền/hạng thành viên.

## 2. Tài khoản Mẫu (Tự động khởi tạo bởi `DataInitializer`)

- **Quản trị viên (`ADMIN`):** `admin@luxe.vn` / `admin123`
- **Khách hàng (`CUSTOMER`):** `khachhang@gmail.com` / `123456`
- **Mã giảm giá đang hoạt động:** `WELCOME50`, `LUXE10`, `VIP200`

## 3. Cách chạy Dự án

### Chạy ngay với H2 File Database (Mặc định - không cần cài đặt thêm):
```powershell
.\gradlew.bat bootRun
```
Server khởi động tại `http://localhost:8080` (hoặc cấu hình cổng trong `application.yml`). Dữ liệu lưu bền vững tại `./data/fashiondb`.

### Chạy với PostgreSQL qua Docker Compose (Tùy chọn):
```powershell
docker compose up -d
.\gradlew.bat bootRun --args="--spring.profiles.active=postgres"
```

### Chạy Bộ Kiểm thử OOP & Tích hợp (JUnit 5):
```powershell
.\gradlew.bat test
```
