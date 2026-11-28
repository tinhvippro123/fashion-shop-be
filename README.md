# Fashion Shop Backend (`fashion-be`) — Đồ án Phát triển Phần mềm Hướng Đối Tượng

Backend RESTful API xây dựng bằng **Java 21 LTS**, **Spring Boot 4.0.8**, **Gradle**, **Spring Data JPA**, **Spring Security (JWT)** cho đề tài **Website Quản lý Bán Quần Áo (`LUXE Fashion`)**.

> 📐 **Tài liệu Báo cáo Phân tích & Thiết kế Hướng đối tượng (Use Case Specs, Activity, Class, 4 Sequence & 2 State Diagrams):** Xem chi tiết tại [`docs/BAO_CAO_THIET_KE_OOP_VA_UML.md`](./docs/BAO_CAO_THIET_KE_OOP_VA_UML.md).

## 1. Điểm nhấn Thiết kế Hướng Đối Tượng (OOP, SOLID, GRASP & 7 Design Patterns)

1. **Tính Trừu tượng (`Abstraction`) & Kế thừa (`Inheritance`):**
   - `BaseEntity` (`@MappedSuperclass`): Lớp cơ sở trừu tượng dùng chung `id`, `createdAt`, `updatedAt` và vòng đời JPA cho toàn bộ **21 thực thể nghiệp vụ (`@Entity`)**.
   - Cây ngoại lệ miền nghiệp vụ kế thừa từ `abstract class DomainException` (`BusinessException`, `ResourceNotFoundException`, `ForbiddenException`, `UnauthorizedException`) độc lập hoàn toàn với HTTP/Spring Web.
   - Các cổng trừu tượng (`DiscountStrategy`, `PaymentStrategy`, `VnPayUrlGenerator`, `VnPaySignatureVerifier`, `OtpService`, `GoogleTokenVerifier`) tách biệt hợp đồng nghiệp vụ khỏi cài đặt hạ tầng.
2. **Tính Đóng gói chặt chẽ (`Encapsulation` - Rich Domain Model, Aggregate Root, Information Hiding & GRASP Information Expert):**
   - Toàn bộ **21/21 thực thể `@Entity`** đều khóa constructor công khai (`@NoArgsConstructor(access = PROTECTED)` cho JPA + `@Builder` kiểm tra bất biến chặn số lượng/giá/tiền âm), không lộ bất kỳ `public setter` nào trên toàn cây kế thừa, và trả về `Collections.unmodifiableList(...)` cho các danh sách `@OneToMany`.
   - Toàn bộ **11/11 REST Controller** nhận dữ liệu đầu vào qua các lớp Request DTO định kiểu chặt chẽ (không dùng `@RequestBody Map` thô), đồng thời che giấu thông tin nhạy cảm nội bộ (`costPrice`, `adminVariants`) khỏi các DTO trả về cho Storefront/Khách hàng.
   - `OrderItem` & `StockImportItem`: Đóng vai trò **Immutable Snapshot** (không phơi bày bất kỳ `public setter` nào sau khi khởi tạo, chỉ gắn liên kết cha qua phương thức package-private `assignToOrder` / `assignToStockImport`).
   - `Product`: Khóa toàn bộ setter công khai; tự kiểm tra điều kiện đủ để đăng bán (`validateReadyForSale`), tự tính chiết khấu (`applyDiscount`) dùng chung cho cả `Product` và `ProductVariant`.
   - `ProductVariant`: Khóa toàn bộ setter công khai; tự kiểm tra trạng thái đang kinh doanh (`ensureAvailableForSale`) trước khi trừ tồn kho (`deductStock`), tính giá vốn bình quân gia quyền khi nhập kho (`importStock`), hoàn kho (`restoreStock`) và tự tính giá bán thực tế `getEffectivePrice()`.
   - `Category`: Khóa setter công khai, đóng gói cấu trúc cây đệ quy (`addChild`, `assignParent` chặn tạo vòng lặp phân cấp, `collectSubtreeIds`, `belongsToRoot`).
   - `Order`, `Cart`, `User`: Đóng vai trò **Aggregate Root** kiểm soát chặt chẽ `OrderItem` (`recalculateTotals`, `confirmOnlinePayment`, `transitionTo`), `CartItem` (`addOrIncreaseVariant`, `updateItemQuantity`) và `UserAddress` (`addAddress`, `updateAddress`, `removeAddress` bảo toàn duy nhất 1 địa chỉ mặc định trên toàn hệ thống).
   - `Voucher`, `Review`, `ContactMessage`, `StockImport`: Tự bảo vệ bất biến nội tại (số sao `1..5`, ngày kết thúc sau ngày bắt đầu, trần giảm `% <= 100`, độ tuổi `13..100`), kiểm tra điều kiện áp dụng (`validateApplicable`, `isUsableAt`), phản hồi (`reply`) và cộng dồn tổng chi phí (`addItem`).
3. **Tính Đa hình (`Polymorphism`), SOLID & 7 GoF Design Patterns (Idiomatic Java 21 & Spring Boot):**
   - **Strategy + Factory Pattern (Chuẩn OCP & DIP):**
     - `DiscountStrategy` (`PercentageDiscountStrategy`, `FixedAmountDiscountStrategy`) tự động đăng ký qua `List<DiscountStrategy>` trong `DiscountStrategyFactory`; `DiscountType` đóng gói điều kiện biên đa hình `validateTerms()`.
     - `PaymentStrategy` (`CodPaymentStrategy`, `BankTransferPaymentStrategy`, `VnPayPaymentStrategy`) điều phối đa hình qua `PaymentStrategyFactory`, trả về Java `record PaymentInitResult` thay vì `null`; `VnPayPaymentStrategy` phụ thuộc cổng `VnPayUrlGenerator` còn `PaymentService` phụ thuộc cổng `VnPaySignatureVerifier` (cùng do `VnPayGatewayAdapter` cài đặt — chuẩn DIP & ISP), và `PaymentMethod` đóng gói nhãn hiển thị cùng cờ trả trước trực tuyến (chuẩn OCP).
   - **Adapter & DIP Ports:** `AuthService` phụ thuộc các cổng trừu tượng `OtpService` (`InMemoryOtpService`) và `GoogleTokenVerifier` (`GoogleJwtPayloadVerifier`), tách biệt hoàn toàn logic điều phối xác thực khỏi cơ chế lưu trữ OTP và giải mã token.
   - **State Pattern (Đa hình trên Java `enum`):** `OrderStatus` override hành vi `allowedNextStatuses()` và `applyEntryEffects(...)` ngay trên từng hằng trạng thái (`PENDING` → `PROCESSING` → `SHIPPING` → `COMPLETED` / `CANCELLED`) thông qua capability interface nội bộ `StateTransitionTarget`, khóa kín không cho phép bên ngoài lách qua `Order.transitionTo(...)`.
   - **Observer Pattern (Spring `ApplicationEventPublisher` + `@EventListener`):** Phát sự kiện `record OrderStatusChangedEvent` cả khi Admin/Khách chuyển trạng thái (`OrderService`) lẫn khi cổng VNPay xác nhận thanh toán trực tuyến (`PaymentService`), để `NotificationService` (thông báo in-app) và `EmailService` (gửi email hoàn tất đơn) lắng nghe độc lập.
   - **Composite Pattern:** `Category` đóng gói cấu trúc cây danh mục đa cấp kèm các phép duyệt đệ quy `collectSubtreeIds()` và `belongsToRoot(slug)`.
   - **Facade, Pure Mapper & Single Responsibility Principle (SRP):** Tách bạch hoàn toàn ngữ cảnh Storefront (`CatalogService`) và Admin Portal (`AdminManagementService`), chia sẻ truy vấn thống kê qua `ProductStatsService`, cùng 2 Pure Mappers (`CatalogMapper`, `OrderMapper`) không phụ thuộc `Repository`.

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
