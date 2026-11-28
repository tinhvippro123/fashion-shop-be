# Báo Cáo Thiết Kế Hướng Đối Tượng & Bộ Sơ Đồ UML — Website Bán Quần Áo LUXE Fashion

> **Môn học:** Phát triển phần mềm hướng đối tượng (OOSD / OOAD)  
> **Đề tài:** Xây dựng Website Quản lý & Bán Quần Áo Trực Tuyến (`LUXE Fashion`)  
> **Nền tảng kỹ thuật:** Backend **Java 21 LTS + Spring Boot 4.0.8 + Spring Data JPA (21 `@Entity`)**, Frontend **Next.js 16 (TypeScript)**

---

## 1. Bảng Đối Chiếu Nguyên Lý Hướng Đối Tượng (4 Trụ Cột OOP, SOLID, GRASP & Design Patterns)

### 1.1. Bốn tính chất cốt lõi của Lập trình Hướng đối tượng (4 Pillars of OOP)

| Tính chất | Cách hiện thực hóa trong mã nguồn `fashion-be` | Lớp / Phương thức tiêu biểu |
| :--- | :--- | :--- |
| **1. Đóng gói (`Encapsulation`)** | - Toàn bộ **21/21 thực thể `@Entity`** ẩn constructor công khai (`PROTECTED` cho JPA, `PRIVATE` cho `@Builder`), kiểm tra bất biến ngay lúc khởi tạo.<br>- `BaseEntity` và **toàn bộ 21/21 thực thể `@Entity`** **không lộ bất kỳ `public setter` nào trên toàn bộ cây kế thừa** — mọi thay đổi trạng thái bắt buộc đi qua phương thức miền.<br>- Toàn bộ danh sách `@OneToMany` trả về `Collections.unmodifiableList(...)`. | - `Product.validateReadyForSale()`, `applyDiscount()`, `updateBasePrice()`, `updateDiscountPercent()`<br>- `ProductColor.activate()`, `deactivate()`, `ProductVariant.ensureAvailableForSale()`, `importStock()`, `deductStock()`, `restoreStock()`<br>- `Category.assignParent()` (chặn chu trình), `updateDetails()`, `addChild()`<br>- `Order.transitionTo()`, `cancelByCustomer()`, `cancelUnpaidCheckout()`, `verifyTrackingPhone()`, `confirmOnlinePayment()`, `recalculateTotals()`<br>- `Voucher.createCampaign()`, `updateDetails()`, `updateUsageLimit()`, `consumeUsage()`<br>- `User.changePasswordHash()`, `addAddress()`, `selectDefaultAddress()`, `UserAddress.updateDetails()`, `rebalanceDefaultAmong()`<br>- `StockImport.createReceipt()`, `Review.updateContent()`, `Review.reply()`, `Notification.markAsRead()`, `ContactMessage.reply()`, `Banner.updateDetails()`, `Color.updateDetails()`, `Size.updateDetails()` |
| **2. Kế thừa (`Inheritance`)** | - Tái sử dụng định danh `id` và dấu vết thời gian (`createdAt`, `updatedAt`, `@PrePersist`, `@PreUpdate`) qua lớp cơ sở trừu tượng `@MappedSuperclass`.<br>- Phân cấp ngoại lệ miền nghiệp vụ kế thừa từ `DomainException` và hoàn toàn độc lập với HTTP/Spring Web. | - `BaseEntity` $\leftarrow$ 21 lớp thực thể (`Product`, `Order`, `User`, `Category`...)<br>- `DomainException` $\leftarrow$ `BusinessException`, `ResourceNotFoundException`, `ForbiddenException`, `UnauthorizedException` |
| **3. Trừu tượng hóa (`Abstraction`)** | - Tách biệt hợp đồng hành vi khỏi chi tiết cài đặt bằng `interface` và `abstract class` cho bài toán tính khuyến mãi, khởi tạo cổng thanh toán, cổng tạo URL VNPay và truy cập dữ liệu. | - `DiscountStrategy`, `PaymentStrategy`, `VnPayUrlGenerator`<br>- `OrderStatus.StateTransitionTarget`<br>- 21 `JpaRepository` interfaces |
| **4. Đa hình (`Polymorphism`)** | - **Đa hình qua Interface (Runtime Polymorphism):** `OrderService` gọi `strategy.calculateDiscount(...)` và `paymentStrategy.initiatePayment(...)` mà không cần biết lớp cụ thể.<br>- **Đa hình trên hằng `enum`:** Mỗi trạng thái của `OrderStatus` tự định nghĩa tập trạng thái kế tiếp hợp lệ, hiệu ứng chuyển trạng thái riêng và mẫu thông báo khách hàng riêng; mỗi trạng thái `PaymentStatus` tự định dạng nhãn thanh toán theo phương thức. | - `PercentageDiscountStrategy` / `FixedAmountDiscountStrategy`<br>- `CodPaymentStrategy` / `BankTransferPaymentStrategy` / `VnPayPaymentStrategy`<br>- `OrderStatus.PENDING`, `PROCESSING`, `SHIPPING`, `COMPLETED`, `CANCELLED` (`formatNotificationTitle()`, `formatNotificationMessage()`)<br>- `PaymentStatus.UNPAID`, `PAID`, `REFUNDED` (`formatLabel()`) |

---

### 1.2. Nguyên lý SOLID & GRASP

| Nguyên lý | Vận dụng thực tế trong dự án |
| :--- | :--- |
| **S — Single Responsibility (SRP)** | Tách bạch trách nhiệm tầng dịch vụ & ánh xạ thuần túy: `CatalogService` (truy vấn Storefront & Facade), `CategoryService` (cây danh mục), `AttributeService` (màu/size), `AdminProductService` (đồng bộ biến thể & tồn đầu kỳ), `AdminVoucherService`, `AdminCustomerService`, `CatalogMapper`, `OrderService`, `OrderMapper` (pure mapper hoàn toàn không phụ thuộc `Repository`). |
| **O — Open/Closed (OCP)** | `DiscountStrategyFactory` và `PaymentStrategyFactory` tự động nạp `List<...Strategy>` vào `EnumMap`. `PaymentMethod` tự đóng gói `displayName` và `onlinePrepaid` — thêm cổng thanh toán mới (ví dụ MoMo) chỉ cần thêm hằng enum và 1 lớp `@Component implements PaymentStrategy`, không sửa logic `Order` hay `OrderService`. |
| **L — Liskov Substitution (LSP)** | Mọi lớp con của `DomainException` và mọi cài đặt của `DiscountStrategy` / `PaymentStrategy` đều thay thế hoàn toàn kiểu cha mà không làm sai lệch hợp đồng (trả về `BigDecimal >= 0` hoặc `PaymentInitResult` không `null`). |
| **I — Interface Segregation (ISP)** | Các interface nhỏ, chuyên biệt đúng 1 mục đích: `VnPayUrlGenerator` (1 hàm), `DiscountStrategy` (2 hàm), `PaymentStrategy` (2 hàm). |
| **D — Dependency Inversion (DIP)** | `VnPayPaymentStrategy` (ở gói `pattern.payment`) phụ thuộc vào abstraction `VnPayUrlGenerator` thay vì phụ thuộc ngược lên lớp cụ thể `PaymentService`; `OrderService` phụ thuộc `ApplicationEventPublisher` thay vì gọi cứng `NotificationService` và `EmailService`. |
| **GRASP — Information Expert & Creator** | Đối tượng nắm giữ thông tin tự thực hiện phép tính và khởi tạo hợp lệ trên thông tin đó: `ProductVariant.getEffectivePrice()` & `estimateDefaultCostPrice()`, `Order.generateOrderCode()` & `verifyTrackingPhone()`, `OrderItem` (tự tính `totalPrice` và `getTotalCost()`), `Cart` (`getTotalItems()`, `getTotalPrice()`), `CartItem.getLineTotal()`, `StockImport.createReceipt()` & `StockImportItem` (tự tính `subtotal`), `Voucher.createCampaign()`, `UserAddress.composeFullAddress()`, `Category.collectSubtreeIds()`, `CustomerTier.fromTotalSpent()`, `PaymentStatus.formatLabel()`. |

---

### 1.3. Sáu Mẫu Thiết Kế (GoF Design Patterns)

1. **Strategy Pattern:** Họ thuật toán tính giảm giá (`DiscountStrategy`) và họ thuật toán khởi tạo thanh toán (`PaymentStrategy`).
2. **Factory Pattern (Registry Factory):** `DiscountStrategyFactory` & `PaymentStrategyFactory` tra cứu chiến lược trong `O(1)` qua `EnumMap`.
3. **State Pattern:** Máy trạng thái đơn hàng đa hình trên `OrderStatus` kết hợp capability interface `StateTransitionTarget` bên trong `Order`.
4. **Observer Pattern:** Phát sự kiện bất biến Java `record OrderStatusChangedEvent` tới `NotificationService` (thông báo in-app) và `EmailService` (gửi email hóa đơn bất đồng bộ).
5. **Composite Pattern:** Thực thể `Category` tự tham chiếu (`parent` – `children`) biểu diễn cây phân loại thời trang đa cấp (`Nam/Nữ` $\rightarrow$ `Áo/Quần/Đầm` $\rightarrow$ `Áo sơ mi/Đầm chữ A...`).
6. **Builder & Facade Pattern:** `@Builder` có kiểm tra bất biến trên toàn bộ thực thể miền; `CatalogService` & `AdminManagementService` đóng vai trò Facade điều phối gọn nhẹ cho tầng Controller.

---

## 2. Sơ Đồ Ca Sử Dụng Tổng Thể (Use Case Diagram)

```mermaid
flowchart LR
    Guest["👤 Khách vãng lai"]
    Member["👤 Thành viên (Customer)"]
    Admin["👤 Quản trị viên (Admin)"]

    Member -. "Kế thừa quyền" .-> Guest

    subgraph Storefront["Phân hệ Khách hàng (Storefront)"]
        UC1(["Duyệt danh mục đa cấp & Tìm kiếm, Lọc SP"])
        UC2(["Quản lý Giỏ hàng & Áp mã Voucher"])
        UC3(["Đặt hàng (COD / Chuyển khoản / VNPay)"])
        UC4(["Tra cứu hành trình đơn hàng bằng Mã + SĐT"])
        UC5(["Đăng ký OTP Email / Đăng nhập JWT & Google"])
        UC6(["Đồng bộ Giỏ hàng, Sổ địa chỉ & Wishlist"])
        UC7(["Nhận thông báo đơn hàng & Đánh giá SP đã mua"])
    end

    subgraph AdminPortal["Phân hệ Quản trị & Kho ERP (Admin Portal)"]
        UC8(["Quản lý Cây danh mục, Màu sắc, Kích cỡ & SP"])
        UC9(["Lập Phiếu nhập kho ERP & Tính giá vốn WAC"])
        UC10(["Duyệt vòng đời Đơn hàng & Hoàn kho khi hủy"])
        UC11(["Quản lý Chiến dịch Voucher & Phản hồi Đánh giá/Liên hệ"])
        UC12(["Xem Dashboard Doanh thu, Giá vốn & Lợi nhuận gộp"])
    end

    Guest --> UC1
    Guest --> UC2
    Guest --> UC3
    Guest --> UC4
    Guest --> UC5

    Member --> UC6
    Member --> UC7

    Admin --> UC8
    Admin --> UC9
    Admin --> UC10
    Admin --> UC11
    Admin --> UC12
```

---

## 3. Sơ Đồ Lớp Mô Hình Miền Cốt Lõi (Domain Class Diagram)

Sơ đồ dưới đây thể hiện quan hệ **Kế thừa (`<|--`)**, **Hợp thành chặt / Composition (`*--`)**, **Kết tập đệ quy / Composite (`o--`)** và **Liên kết (`-->`)** khớp chính xác với mã nguồn gói `com.fashionshop.be.domain`:

```mermaid
classDiagram
    class BaseEntity {
        <<abstract>>
        -Long id
        -LocalDateTime createdAt
        -LocalDateTime updatedAt
        #onCreate() void
        #onUpdate() void
    }

    class Category {
        -Category parent
        -List~Category~ children
        -String name
        -String slug
        -boolean isActive
        +assignParent(Category) void
        +updateDetails(...) void
        +addChild(Category) void
        +collectSubtreeIds() Set~Long~
        +belongsToRoot(String) boolean
    }

    class Product {
        -String name
        -String slug
        -String skuPrefix
        -BigDecimal basePrice
        -int discountPercent
        -boolean isActive
        -List~ProductColor~ productColors
        +addProductColor(ProductColor) void
        +removeProductColor(ProductColor) void
        +updateBasePrice(BigDecimal) void
        +updateDiscountPercent(int) void
        +validateReadyForSale() void
        +applyDiscount(BigDecimal) BigDecimal
        +getEffectivePrice() BigDecimal
        +getTotalStock() int
    }

    class ProductColor {
        -boolean isActive
        -List~ProductImage~ images
        -List~ProductVariant~ variants
        +activate() void
        +deactivate() void
        +replaceImages(List~String~) void
        +addVariant(ProductVariant) void
        +removeVariant(ProductVariant) void
    }

    class ProductVariant {
        -String sku
        -BigDecimal price
        -BigDecimal costPrice
        -int stock
        +estimateDefaultCostPrice(BigDecimal)$ BigDecimal
        +ensureAvailableForSale() void
        +getBaseSellingPrice() BigDecimal
        +getEffectivePrice() BigDecimal
        +importStock(int, BigDecimal) void
        +deductStock(int) void
        +restoreStock(int) void
        +updateSellingPrice(BigDecimal) void
        +updateCostPrice(BigDecimal) void
        +updateIdentity(Size, String) void
    }

    class Order {
        -String orderCode
        -PaymentMethod paymentMethod
        -PaymentStatus paymentStatus
        -OrderStatus status
        -BigDecimal subtotal
        -BigDecimal discountAmount
        -BigDecimal shippingFee
        -BigDecimal totalAmount
        -List~OrderItem~ items
        +generateOrderCode(LocalDateTime)$ String
        +addItem(OrderItem) void
        +applyVoucherCode(String) void
        +attachCustomerIfAbsent(User) void
        +verifyTrackingPhone(String) void
        +cancelByCustomer(User, String) void
        +cancelUnpaidCheckout(String) void
        +recalculateTotals(BigDecimal, BigDecimal) void
        +confirmOnlinePayment() void
        +transitionTo(OrderStatus, String) void
    }

    class OrderItem {
        -String productName
        -String colorName
        -String sizeName
        -String sku
        -int quantity
        -BigDecimal unitPrice
        -BigDecimal costPrice
        -BigDecimal totalPrice
        +getTotalCost() BigDecimal
        ~assignToOrder(Order) void
    }

    class StockImport {
        -String importCode
        -String supplierName
        -BigDecimal totalCost
        -List~StockImportItem~ items
        +createReceipt(String, String, String)$ StockImport
        +addItem(StockImportItem) void
        +recalculateTotalCost() void
    }

    class StockImportItem {
        -int quantity
        -BigDecimal unitCost
        -BigDecimal subtotal
        ~assignToStockImport(StockImport) void
    }

    class Voucher {
        -String code
        -DiscountType discountType
        -BigDecimal discountValue
        -BigDecimal minOrderValue
        -BigDecimal maxDiscountAmount
        -Integer usageLimit
        -int usedCount
        -VoucherStatus status
        +createCampaign(...)$ Voucher
        +isUsableAt(LocalDateTime) boolean
        +validateApplicable(BigDecimal, LocalDateTime) void
        +consumeUsage() void
        +restoreUsage() void
        +updateUsageLimit(Integer) void
        +updateDetails(...) void
    }

    class Cart {
        -User user
        -List~CartItem~ items
        +addItem(CartItem) void
        +removeItem(CartItem) void
        +clear() void
        +getTotalItems() int
        +getTotalPrice() BigDecimal
    }

    class User {
        -String email
        -String fullName
        -String gender
        -LocalDate dateOfBirth
        -Role role
        -UserStatus status
        -List~UserAddress~ addresses
        +updateProfile(...) void
        +changePasswordHash(String) void
        +fillPhoneIfAbsent(String) boolean
        +addAddress(UserAddress) void
        +selectDefaultAddress(UserAddress) void
        +removeAddress(UserAddress) void
        +lockAccount() void
        +unlockAccount() void
    }

    class Review {
        -int rating
        -String comment
        -String adminReply
        -boolean isVisible
        +updateContent(int, String) void
        +reply(String) void
        +toggleVisibility() void
    }

    BaseEntity <|-- Category
    BaseEntity <|-- Product
    BaseEntity <|-- ProductColor
    BaseEntity <|-- ProductVariant
    BaseEntity <|-- Order
    BaseEntity <|-- OrderItem
    BaseEntity <|-- StockImport
    BaseEntity <|-- StockImportItem
    BaseEntity <|-- Voucher
    BaseEntity <|-- Cart
    BaseEntity <|-- User
    BaseEntity <|-- Review

    Category o-- "0..*" Category : parent / children
    Category "1" <-- "0..*" Product : belongs to
    Product "1" *-- "1..*" ProductColor : owns
    ProductColor "1" *-- "1..*" ProductVariant : owns
    Order "1" *-- "1..*" OrderItem : owns snapshot
    OrderItem "0..*" --> "0..1" ProductVariant : references
    StockImport "1" *-- "1..*" StockImportItem : owns snapshot
    StockImportItem "0..*" --> "1" ProductVariant : updates WAC
    User "1" <-- "0..*" Order : places
    User "1" <-- "0..*" Review : writes
    Product "1" <-- "0..*" Review : receives
```

---

## 4. Sơ Đồ Lớp Các Mẫu Thiết Kế & Cây Ngoại Lệ (Design Patterns Class Diagram)

```mermaid
classDiagram
    class DiscountStrategy {
        <<interface>>
        +getSupportedType() DiscountType
        +calculateDiscount(BigDecimal, Voucher) BigDecimal
    }

    class PercentageDiscountStrategy {
        +getSupportedType() DiscountType
        +calculateDiscount(BigDecimal, Voucher) BigDecimal
    }

    class FixedAmountDiscountStrategy {
        +getSupportedType() DiscountType
        +calculateDiscount(BigDecimal, Voucher) BigDecimal
    }

    class DiscountStrategyFactory {
        -Map~DiscountType, DiscountStrategy~ strategies
        +getStrategy(DiscountType) DiscountStrategy
    }

    class PaymentStrategy {
        <<interface>>
        +getSupportedMethod() PaymentMethod
        +initiatePayment(Order, String) PaymentInitResult
    }

    class CodPaymentStrategy {
        +initiatePayment(Order, String) PaymentInitResult
    }

    class BankTransferPaymentStrategy {
        +initiatePayment(Order, String) PaymentInitResult
    }

    class VnPayPaymentStrategy {
        -VnPayUrlGenerator vnPayUrlGenerator
        +initiatePayment(Order, String) PaymentInitResult
    }

    class VnPayUrlGenerator {
        <<interface>>
        +createVnPayPaymentUrl(Order, String) String
    }

    class PaymentService {
        +createVnPayPaymentUrl(Order, String) String
        +verifyVnPayCallback(Map) VnPayCallbackResult
    }

    class PaymentStrategyFactory {
        -Map~PaymentMethod, PaymentStrategy~ strategies
        +getStrategy(PaymentMethod) PaymentStrategy
    }

    class OrderStatusChangedEvent {
        <<record>>
        +Order order
        +OrderStatus newStatus
    }

    class DomainException {
        <<abstract>>
        -ErrorCode errorCode
    }

    class BusinessException
    class ResourceNotFoundException
    class ForbiddenException
    class UnauthorizedException

    DiscountStrategy <|.. PercentageDiscountStrategy
    DiscountStrategy <|.. FixedAmountDiscountStrategy
    DiscountStrategyFactory o-- "1..*" DiscountStrategy : selects

    PaymentStrategy <|.. CodPaymentStrategy
    PaymentStrategy <|.. BankTransferPaymentStrategy
    PaymentStrategy <|.. VnPayPaymentStrategy
    PaymentStrategyFactory o-- "1..*" PaymentStrategy : selects
    VnPayPaymentStrategy --> VnPayUrlGenerator : depends on (DIP)
    VnPayUrlGenerator <|.. PaymentService : implements

    DomainException <|-- BusinessException
    DomainException <|-- ResourceNotFoundException
    DomainException <|-- ForbiddenException
    DomainException <|-- UnauthorizedException
```

---

## 5. Sơ Đồ Tuần Tự Luồng Đặt Hàng & Thanh Toán Đa Hình (Sequence Diagram)

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Khách hàng
    participant OC as OrderController
    participant OS as OrderService
    participant PV as ProductVariant
    participant V as Voucher
    participant DSF as DiscountStrategyFactory
    participant DS as DiscountStrategy
    participant O as Order
    participant PSF as PaymentStrategyFactory
    participant PS as PaymentStrategy

    Customer->>OC: POST /api/orders (CreateOrderRequest)
    OC->>OS: createOrder(request, clientIp)

    loop Với từng sản phẩm trong đơn
        OS->>PV: findByIdForUpdate(variantId) [Pessimistic Lock]
        OS->>PV: deductStock(quantity)
        OS->>PV: getEffectivePrice()
        OS->>O: addItem(OrderItem snapshot)
    end

    OS->>O: recalculateTotals(shippingFee, 0)

    opt Có nhập mã giảm giá (voucherCode)
        OS->>V: validateApplicable(subtotal, now)
        OS->>DSF: getStrategy(voucher.discountType)
        DSF-->>OS: DiscountStrategy
        OS->>DS: calculateDiscount(subtotal, voucher)
        DS-->>OS: discountAmount
        OS->>V: consumeUsage()
        OS->>O: recalculateTotals(shippingFee, discountAmount)
    end

    OS->>PSF: getStrategy(order.paymentMethod)
    PSF-->>OS: PaymentStrategy
    OS->>PS: initiatePayment(savedOrder, clientIp)
    PS-->>OS: PaymentInitResult(requiresRedirect, redirectUrl)
    OS-->>OC: OrderResponseDto
    OC-->>Customer: 200 OK ApiResponse<OrderResponseDto>
```

---

## 6. Sơ Đồ Máy Trạng Thái Đơn Hàng & Observer Event (State Machine Diagram)

```mermaid
stateDiagram-v2
    [*] --> PENDING : Khởi tạo đơn hàng (Order.builder)

    PENDING --> PROCESSING : Admin xác nhận / VNPay callback thành công\n[confirmOnlinePayment() / enterProcessing()]
    PENDING --> CANCELLED : Khách hủy hoặc Admin hủy\n[restoreStock() + restoreUsage()]

    PROCESSING --> SHIPPING : Bàn giao đơn vị vận chuyển\n[enterShipping() -> ghi shippingAt]
    PROCESSING --> CANCELLED : Admin hủy đơn\n[restoreStock() + hoàn tiền nếu PAID]

    SHIPPING --> COMPLETED : Giao hàng thành công\n[enterCompleted() -> PAID, phát Event gửi Email + Notification]
    SHIPPING --> CANCELLED : Giao thất bại / Hoàn hàng\n[restoreStock() + REFUNDED nếu PAID]

    COMPLETED --> [*]
    CANCELLED --> [*]
```

---

## 7. Gợi Ý Trả Lời Nhanh Khi Giảng Viên Hỏi Vấn Đáp

1. ***"Tại sao dự án của em là Hướng đối tượng thực sự chứ không phải lập trình thủ tục trên Spring Boot?"***
   - Trả lời: Trong đồ án này, `Service` chỉ đóng vai trò **Application Coordinator** (quản lý giao dịch `@Transactional`, gọi Repository, phát sự kiện), còn **logic nghiệp vụ cốt lõi và bảo vệ bất biến nằm trong chính các Domain Entity**: `ProductVariant` tự tính giá vốn bình quân gia quyền khi nhập kho và chặn âm kho; `Order` tự tính tổng tiền và kiểm soát máy trạng thái; `OrderItem` là bản ghi lịch sử bất biến không có setter công khai; `Category` tự duyệt đệ quy cây danh mục.
2. ***"Nếu thầy yêu cầu thêm loại khuyến mãi 'Mua từ 1 triệu giảm tối đa phí ship' hoặc thêm cổng thanh toán MoMo thì em sửa ở đâu?"***
   - Trả lời: Nhờ áp dụng **Strategy + Registry Factory** theo nguyên lý **Open/Closed (OCP)** và **Dependency Inversion (DIP)**, em chỉ cần khai báo thêm hằng trong `enum` và tạo một lớp `@Component` mới thực thi `DiscountStrategy` hoặc `PaymentStrategy`. Spring tự động tiêm lớp mới vào `EnumMap` của Factory mà **không cần sửa lại `OrderService` hay Factory cũ**.
3. ***"Tại sao khi đơn hàng chuyển trạng thái hoàn tất, `OrderService` không gọi thẳng `EmailService.sendEmail()`?"***
   - Trả lời: Để đảm bảo **Low Coupling (GRASP)** và **Single Responsibility (SOLID)** thông qua **Observer Pattern**: `OrderService` chỉ phát sự kiện `OrderStatusChangedEvent`, còn `NotificationService` và `EmailService` tự đăng ký `@EventListener` độc lập. Nhờ vậy, nếu sau này thêm tích hợp cộng điểm tích lũy hoặc bắn thông báo Zalo OA, `OrderService` hoàn toàn không phải sửa đổi.
