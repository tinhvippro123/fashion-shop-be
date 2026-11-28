# Báo Cáo Phân Tích & Thiết Kế Hướng Đối Tượng (OOAD & UML) — Website Bán Quần Áo LUXE Fashion

> **Môn học:** Phát triển phần mềm hướng đối tượng (Object-Oriented Software Development — OOSD / OOAD)  
> **Đề tài:** Xây dựng Website Quản lý & Bán Quần Áo Trực Tuyến (`LUXE Fashion`)  
> **Nền tảng kỹ thuật:** Backend **Java 21 LTS + Spring Boot 4.0.8 + Spring Data JPA (21 `@Entity`)**, Frontend **Next.js 16 (TypeScript)**

---

## 1. Bảng Đối Chiếu Nguyên Lý Hướng Đối Tượng (4 Trụ Cột OOP, SOLID, GRASP & Design Patterns)

### 1.1. Bốn tính chất cốt lõi của Lập trình Hướng đối tượng (4 Pillars of OOP)

| Tính chất | Cách hiện thực hóa trong mã nguồn `fashion-be` | Lớp / Phương thức tiêu biểu |
| :--- | :--- | :--- |
| **1. Đóng gói (`Encapsulation`)** | - Toàn bộ **21/21 thực thể `@Entity`** ẩn constructor công khai (`PROTECTED` cho JPA, `PRIVATE` cho `@Builder`), kiểm tra bất biến ngay lúc khởi tạo.<br>- `BaseEntity` và **toàn bộ 21/21 thực thể `@Entity`** **không lộ bất kỳ `public setter` nào trên toàn bộ cây kế thừa** — mọi thay đổi trạng thái bắt buộc đi qua phương thức miền.<br>- Toàn bộ danh sách `@OneToMany` trả về `Collections.unmodifiableList(...)`.<br>- Mọi thao tác sổ địa chỉ trên toàn hệ thống (`AuthService`, `AccountService`, `AdminCustomerService`) đều đi qua **Aggregate Root `User`**; mọi biến động giỏ hàng đều đi qua **Aggregate Root `Cart`**.<br>- Toàn bộ **11/11 REST Controller** dùng Request DTO định kiểu chặt chẽ (không dùng `@RequestBody Map` thô), che giấu dữ liệu nội bộ (`costPrice`, `adminVariants`) khỏi DTO phía Storefront/Khách hàng và ẩn chuỗi JWT thô qua `HttpOnly Cookie` + `AuthResponse.withoutToken()` (*Information Hiding*). | - `Product.validateReadyForSale()`, `findColorByName()`, `applyDiscount()`, `updateBasePrice()`, `updateDiscountPercent()`<br>- `ProductColor.activate()`, `deactivate()`, `findVariantByIdOrSizeName()`, `addUniqueImageUrl()`, `ProductVariant.ensureAvailableForSale()`, `importStock()`, `deductStock()`, `restoreStock()`<br>- `Category.assignParent()` (chặn chu trình), `updateDetails()`, `addChild()`<br>- `Order.transitionTo()`, `cancelByCustomer()`, `cancelUnpaidCheckout()`, `ensurePayableBy()`, `verifyTrackingPhone()`, `confirmOnlinePayment()`, `recalculateTotals()`, `OrderItem.releaseReservedStock()`<br>- `Voucher.createCampaign()`, `updateDetails()`, `updateUsageLimit()`, `consumeUsage()`, `resolvePhase()`<br>- `User.changePasswordHash()`, `addAddress()`, `updateAddress()`, `removeAddress()`, `UserAddress.composeFullAddress()`, `rebalanceDefaultAmong()`<br>- `Cart.addOrIncreaseVariant()`, `removeItemsByVariantId()`, `StockImport.createReceipt()`, `Review.updateContent()`, `Review.reply()`, `Notification.markAsRead()`, `ContactMessage.reply()`, `Banner.updateDetails()`, `Color.updateDetails()`, `Size.updateDetails()` |
| **2. Kế thừa (`Inheritance`)** | - Tái sử dụng định danh `id` và dấu vết thời gian (`createdAt`, `updatedAt`, `@PrePersist`, `@PreUpdate`) qua lớp cơ sở trừu tượng `@MappedSuperclass`.<br>- Phân cấp ngoại lệ miền nghiệp vụ kế thừa từ `DomainException` và hoàn toàn độc lập với HTTP/Spring Web. | - `BaseEntity` $\leftarrow$ 21 lớp thực thể (`Product`, `Order`, `User`, `Category`...)<br>- `DomainException` $\leftarrow$ `BusinessException`, `ResourceNotFoundException`, `ForbiddenException`, `UnauthorizedException` |
| **3. Trừu tượng hóa (`Abstraction`)** | - Tách biệt hợp đồng hành vi khỏi chi tiết cài đặt bằng `interface` và `abstract class` cho bài toán tính khuyến mãi, khởi tạo thanh toán, tạo URL & xác thực chữ ký VNPay, cấp phát/xác thực OTP, xác thực Google OAuth và truy cập dữ liệu. | - `DiscountStrategy`, `PaymentStrategy`, `VnPayUrlGenerator`, `VnPaySignatureVerifier`<br>- `OtpService`, `GoogleTokenVerifier`<br>- `OrderStatus.StateTransitionTarget`<br>- 21 `JpaRepository` interfaces |
| **4. Đa hình (`Polymorphism`)** | - **Đa hình qua Interface (Runtime Polymorphism):** `OrderService` gọi `strategy.calculateDiscount(...)` và `paymentStrategy.initiatePayment(...)`; `AuthService` gọi `otpService.verifyAndConsumeOtp(...)` và `googleTokenVerifier.verifyAndExtractProfile(...)` mà không phụ thuộc cài đặt cụ thể.<br>- **Đa hình trên hằng `enum`:** Mỗi trạng thái của `OrderStatus` tự định nghĩa tập trạng thái kế tiếp hợp lệ và hiệu ứng chuyển trạng thái riêng; mỗi hằng của `DiscountType` tự kiểm tra điều kiện biên qua `validateTerms()` và tự định dạng nhãn quyền lợi qua `formatBenefit()`; mỗi trạng thái `PaymentStatus` tự định dạng nhãn hiển thị theo phương thức. | - `PercentageDiscountStrategy` / `FixedAmountDiscountStrategy`<br>- `CodPaymentStrategy` / `BankTransferPaymentStrategy` / `VnPayPaymentStrategy`<br>- `VnPayGatewayAdapter`, `InMemoryOtpService`, `GoogleJwtPayloadVerifier`<br>- `OrderStatus.PENDING`, `PROCESSING`, `SHIPPING`, `COMPLETED`, `CANCELLED` (`allowedNextStatuses()`, `applyEntryEffects()`)<br>- `DiscountType.PERCENTAGE`, `FIXED_AMOUNT` (`validateTerms()`, `formatBenefit()`)<br>- `PaymentStatus.UNPAID`, `PAID`, `REFUNDED` (`formatLabel()`) |

---

### 1.2. Nguyên lý SOLID & GRASP

| Nguyên lý | Vận dụng thực tế trong dự án |
| :--- | :--- |
| **S — Single Responsibility (SRP)** | Phân tách rạch ròi theo ngữ cảnh nghiệp vụ: `CatalogService` (truy vấn Storefront thuần túy), `AdminManagementService` (Facade quản trị duy nhất cho `AdminController`), `ProductStatsService` (tổng hợp sao đánh giá & sản lượng bán), `CategoryService`, `AttributeService`, `AdminProductService`, `AdminVoucherService`, `AdminCustomerService`, `AuthService`, `OtpService`, `GoogleTokenVerifier`, `OrderService`, `PaymentService`, `VnPayGatewayAdapter` và **4 Pure Mappers** (`CatalogMapper`, `OrderMapper`, `UserMapper`, `StockImportMapper` không phụ thuộc `Repository`). |
| **O — Open/Closed (OCP)** | `DiscountStrategyFactory` và `PaymentStrategyFactory` tự động nạp `List<...Strategy>` vào `EnumMap`. Quy tắc hợp lệ và định dạng hiển thị theo từng loại khuyến mãi nằm trong hàm đa hình `DiscountType.validateTerms()` và `formatBenefit()`. Thêm loại giảm giá mới hoặc cổng thanh toán mới (ví dụ MoMo) chỉ cần thêm hằng `enum` và 1 lớp `@Component` mới mà không phải sửa `Order`, `OrderService` hay `CatalogMapper`. |
| **L — Liskov Substitution (LSP)** | Mọi lớp con của `DomainException` và mọi cài đặt của `DiscountStrategy`, `PaymentStrategy`, `VnPayUrlGenerator`, `OtpService`, `GoogleTokenVerifier` đều tuân thủ nghiêm ngặt hợp đồng kiểu cha (không trả về `null` trái quy ước, bảo toàn hậu điều kiện). |
| **I — Interface Segregation (ISP)** | Các interface nhỏ gọn, chuyên biệt đúng một vai trò: `VnPayUrlGenerator` (1 hàm tạo URL), `VnPaySignatureVerifier` (1 hàm kiểm chứng HMAC), `GoogleTokenVerifier` (1 hàm), `DiscountStrategy` (2 hàm), `PaymentStrategy` (2 hàm), `OtpService` (4 hàm). |
| **D — Dependency Inversion (DIP)** | `VnPayPaymentStrategy` phụ thuộc abstraction `VnPayUrlGenerator` và `PaymentService` phụ thuộc abstraction `VnPaySignatureVerifier` (cùng được cài đặt bởi `VnPayGatewayAdapter`) thay vì phụ thuộc lớp cụ thể; `AuthService` phụ thuộc `OtpService` và `GoogleTokenVerifier` thay vì `ConcurrentHashMap` hay thư viện giải mã token cụ thể; `OrderService` phụ thuộc `ApplicationEventPublisher` thay vì gọi cứng `NotificationService` và `EmailService`. |
| **GRASP — Information Expert, Creator, Low Coupling & High Cohesion** | Đối tượng nắm giữ thông tin tự thực hiện phép tính và khởi tạo hợp lệ: `ProductVariant` (tính `effectivePrice`, `importStock` WAC, `deductStock`), `Order` (`generateOrderCode`, `recalculateTotals`, `transitionTo`, `resolveConfirmedAt` / `resolveShippingAt` / `resolveCompletedAt` / `resolveCancelledAt`), `OrderItem` (`totalPrice`, `getTotalCost`, `releaseReservedStock`), `Cart` (`addOrIncreaseVariant`, `getTotalPrice`), `StockImport.createReceipt()`, `Voucher.createCampaign()`, `UserAddress.composeFullAddress()`, `Category.collectSubtreeIds()`, `CustomerTier.fromTotalSpent()`. |

---

### 1.3. Bảy Mẫu Thiết Kế (GoF Design Patterns)

1. **Strategy Pattern:** Họ thuật toán tính giảm giá (`DiscountStrategy`) và họ thuật toán khởi tạo thanh toán (`PaymentStrategy`).
2. **Factory Pattern (Registry Factory):** `DiscountStrategyFactory` & `PaymentStrategyFactory` tra cứu chiến lược trong `O(1)` qua `EnumMap`.
3. **State Pattern:** Máy trạng thái đơn hàng đa hình trên `OrderStatus` kết hợp capability interface `StateTransitionTarget` khóa kín bên trong `Order`.
4. **Observer Pattern:** Phát sự kiện bất biến Java `record OrderStatusChangedEvent` tới `NotificationService` (thông báo in-app) và `EmailService` (gửi email hóa đơn bất đồng bộ); phát `ProductVariantRemovedEvent` tới `CartService` để dọn dẹp biến thể ngừng bán qua `Cart` Aggregate Root mà không tạo phụ thuộc chéo.
5. **Composite Pattern:** Thực thể `Category` tự tham chiếu (`parent` – `children`) biểu diễn cây phân loại thời trang đa cấp (`Nam/Nữ` $\rightarrow$ `Áo/Quần/Đầm` $\rightarrow$ `Áo sơ mi/Đầm chữ A...`) kèm kiểm tra chống chu trình.
6. **Adapter Pattern:** `GoogleJwtPayloadVerifier` chuyển đổi chuỗi JWT Credential từ Google Identity Services sang miền nội bộ `GoogleUserProfile` thông qua cổng `GoogleTokenVerifier`; `VnPayGatewayAdapter` bọc giao thức tạo URL thanh toán và kiểm chứng chữ ký số HMAC-SHA512 của VNPay qua hai cổng phân tách `VnPayUrlGenerator` & `VnPaySignatureVerifier` (tách biệt hoàn toàn khỏi `PaymentService`).
7. **Builder & Facade Pattern:** `@Builder` kiểm tra bất biến trên toàn bộ 21 thực thể miền; `CatalogService` (Storefront Facade) và `AdminManagementService` (Admin ERP & Bán hàng Facade đứng trước 9 service quản trị lõi cho `AdminController`, tách biệt với các module CMS độc lập như `BannerController`, `ContactController`) cung cấp giao diện điều phối nhất quán cho tầng Controller.

---

## 2. Phân Tích Yêu Cầu Hướng Đối Tượng (OOA) — Sơ Đồ & Đặc Tả Use Case

### 2.1. Sơ Đồ Ca Sử Dụng Tổng Thể (Use Case Diagram với `<<include>>`, `<<extend>>` & Kế thừa Tác nhân)

```mermaid
flowchart LR
    Guest["👤 Khách vãng lai (Guest)"]
    Member["👤 Thành viên (Customer)"]
    Admin["👤 Quản trị viên (Admin)"]
    VnPayGW["🏦 Cổng VNPay Sandbox"]

    Member -- "Kế thừa tác nhân" --> Guest

    subgraph Storefront["Phân hệ Khách hàng (Storefront)"]
        UC1(["UC01: Duyệt cây danh mục, Tìm kiếm & Lọc SP"])
        UC2(["UC02: Quản lý Giỏ hàng"])
        UC3(["UC03: Đặt hàng (Checkout)"])
        UC3A(["Kiểm tra mở bán & Trừ tồn kho biến thể"])
        UC3B(["Áp dụng mã giảm giá Voucher"])
        UC3C(["Thanh toán trực tuyến VNPay"])
        UC4(["UC04: Tra cứu đơn hàng bằng Mã + SĐT"])
        UC5(["UC05: Đăng ký OTP / Đăng nhập JWT & Google"])
        UC6(["UC06: Đồng bộ Giỏ hàng, Sổ địa chỉ & Wishlist"])
        UC7(["UC07: Đánh giá SP đã mua hoàn tất"])
        UC8(["UC08: Hủy đơn hàng chờ xác nhận"])
    end

    subgraph AdminPortal["Phân hệ Quản trị & Kho ERP (Admin Portal)"]
        UC9(["UC09: Quản lý Danh mục, Màu/Size & Sản phẩm"])
        UC10(["UC10: Lập Phiếu nhập kho ERP"])
        UC10A(["Tính lại giá vốn bình quân WAC"])
        UC11(["UC11: Duyệt chuyển trạng thái Đơn hàng"])
        UC11A(["Hoàn kho & Hoàn lượt Voucher"])
        UC11B(["Phát sự kiện Thông báo & Email"])
        UC12(["UC12: Quản lý Chiến dịch Voucher & CSKH"])
        UC13(["UC13: Xem Dashboard Doanh thu & Lợi nhuận gộp"])
    end

    Guest --> UC1
    Guest --> UC2
    Guest --> UC3
    Guest --> UC4
    Guest --> UC5

    Member --> UC6
    Member --> UC7
    Member --> UC8

    Admin --> UC9
    Admin --> UC10
    Admin --> UC11
    Admin --> UC12
    Admin --> UC13

    UC3 -. "<<include>>" .-> UC3A
    UC3B -. "<<extend>>" .-> UC3
    UC3C -. "<<extend>>" .-> UC3
    UC3C --> VnPayGW

    UC8 -. "<<include>>" .-> UC11A
    UC10 -. "<<include>>" .-> UC10A
    UC11 -. "<<include>>" .-> UC11B
    UC11A -. "<<extend>> (khi hủy)" .-> UC11
```

---

### 2.2. Bảng Đặc Tả Chi Tiết Các Ca Sử Dụng Cốt Lõi (Use Case Specifications)

#### Đặc tả UC03: Đặt hàng & Khởi tạo Thanh toán Đa hình (`Place Order`)

| Mục đặc tả | Nội dung chi tiết |
| :--- | :--- |
| **Mã & Tên Use Case** | `UC03` — Đặt hàng & Khởi tạo Thanh toán (`OrderController.createOrder` $\rightarrow$ `OrderService.createOrder`) |
| **Tác nhân (Actors)** | Khách vãng lai (`Guest`), Thành viên (`Customer`), Hệ thống Cổng VNPay (tác nhân phụ khi chọn `VNPAY`). |
| **Tiền điều kiện (Preconditions)** | Giỏ hàng có ít nhất 1 biến thể sản phẩm (`ProductVariant`) với số lượng yêu cầu $\ge 1$; thông tin người nhận (Họ tên, SĐT 10 số hợp lệ, Địa chỉ giao hàng) đầy đủ. |
| **Hậu điều kiện (Postconditions)** | 1. Bản ghi `Order` (trạng thái `PENDING`, `UNPAID`) cùng danh sách bản chụp bất biến `OrderItem` (lưu cứng `unitPrice`, `costPrice`, `sku`, tên màu/size) được lưu bền vững.<br>2. Tồn kho từng `ProductVariant` giảm đúng bằng số lượng đặt dưới khóa bi quan `PESSIMISTIC_WRITE`.<br>3. Nếu có Voucher hợp lệ, `usedCount` tăng 1 (chuyển `EXPIRED` nếu chạm `usageLimit`).<br>4. Nếu là Thành viên, giỏ hàng DB được làm rỗng và địa chỉ giao hàng mới được đồng bộ vào `User` Aggregate Root. |
| **Luồng sự kiện chính (Main Flow)** | 1. Khách hàng gửi `CreateOrderRequest` (thông tin nhận hàng, phương thức thanh toán, mã Voucher tùy chọn, danh sách `variantId` + `quantity`).<br>2. Hệ thống sinh mã đơn duy nhất qua `Order.generateOrderCode(now)` và khởi tạo `Order` Aggregate Root.<br>3. Với mỗi dòng mặt hàng, hệ thống khóa dòng `ProductVariant` (`SELECT ... FOR UPDATE`), gọi `variant.deductStock(qty)` (tự kiểm tra sản phẩm/màu đang mở bán và đủ tồn), lấy `variant.getEffectivePrice()` và gắn `OrderItem` vào `Order`.<br>4. `Order.recalculateTotals(shippingFee, 0)` tính tạm tính ban đầu.<br>5. Nếu có `voucherCode`, hệ thống khóa dòng `Voucher`, gọi `voucher.validateApplicable(subtotal, now)`, lấy `DiscountStrategy` từ `DiscountStrategyFactory`, tính tiền giảm, gọi `voucher.consumeUsage()` và tính lại tổng thanh toán.<br>6. Lưu `Order`, tra cứu `PaymentStrategy` từ `PaymentStrategyFactory` và gọi `initiatePayment(order, clientIp)` trả về `PaymentInitResult` (kèm `redirectUrl` nếu là `VNPAY`). |
| **Luồng ngoại lệ (Exception Flows)** | - **E1 (Sản phẩm ngừng kinh doanh):** `ProductVariant.ensureAvailableForSale()` ném `BusinessException(PRODUCT_STOPPED_BUSINESS)` $\rightarrow$ Rollback toàn bộ giao dịch.<br>- **E2 (Không đủ tồn kho / Oversell):** `ProductVariant.deductStock()` ném `BusinessException(INSUFFICIENT_STOCK)` $\rightarrow$ Rollback toàn bộ giao dịch.<br>- **E3 (Voucher hết hạn / chưa tới giờ / hết lượt / chưa đủ đơn tối thiểu):** `Voucher.validateApplicable()` ném `BusinessException` tương ứng $\rightarrow$ Rollback, không trừ kho. |

#### Đặc tả UC03C: Xác nhận Thanh toán Trực tuyến VNPay & Thông báo Observer

| Mục đặc tả | Nội dung chi tiết |
| :--- | :--- |
| **Mã & Tên Use Case** | `UC03C` — Xác thực kết quả giao dịch VNPay (`PaymentController` $\rightarrow$ `PaymentService`) |
| **Tác nhân (Actors)** | Cổng thanh toán VNPay / Trình duyệt Khách hàng. |
| **Tiền điều kiện (Preconditions)** | Đơn hàng đã tồn tại với `paymentMethod = VNPAY`, chưa bị hủy (`status != CANCELLED`). |
| **Hậu điều kiện (Postconditions)** | Chữ ký HMAC-SHA512 hợp lệ; `Order` chuyển `paymentStatus = PAID`, `status = PROCESSING`, ghi nhận `confirmedAt`; sự kiện `OrderStatusChangedEvent` được phát tới `NotificationService`. |
| **Luồng sự kiện chính (Main Flow)** | 1. Cổng VNPay chuyển hướng về `/api/payment/vnpay/callback` kèm các tham số `vnp_*` và `vnp_SecureHash`.<br>2. `PaymentService.verifyVnPayCallback()` ủy quyền cho cổng `VnPaySignatureVerifier` băm lại toàn bộ trường `vnp_*` bằng HMAC-SHA512 và đối chiếu với `vnp_SecureHash`.<br>3. Khi `vnp_ResponseCode == "00"`, hệ thống nạp `Order`, quy đổi `vnp_Amount / 100` sang `paidAmount` và gọi phương thức miền `order.confirmOnlinePayment(paidAmount)`.<br>4. `Order` kiểm tra bất biến `paidAmount == totalAmount`, cập nhật `paymentStatus = PAID` và ủy quyền sang máy trạng thái `transitionTo(OrderStatus.PROCESSING, null)` để đóng dấu `confirmedAt`.<br>5. `PaymentService` phát `OrderStatusChangedEvent(savedOrder, PROCESSING)` qua `ApplicationEventPublisher`. |
| **Luồng ngoại lệ (Exception Flows)** | - **E1 (Thiếu hoặc sai chữ ký HMAC-SHA512):** Ném `BusinessException(VNPAY_SIGNATURE_MISSING / VNPAY_SIGNATURE_INVALID)` $\rightarrow$ Từ chối cập nhật đơn.<br>- **E2 (Số tiền callback lệch với tổng đơn hàng):** `Order.confirmOnlinePayment(paidAmount)` ném `BusinessException(PAYMENT_AMOUNT_MISMATCH)` $\rightarrow$ Rollback giao dịch.<br>- **E3 (Giao dịch bị hủy ở cổng ngân hàng, mã khác `"00"`):** Giữ nguyên đơn ở trạng thái `PENDING` + `UNPAID` để khách có thể thanh toán lại hoặc hủy đơn chưa thanh toán (`cancelUnpaidCheckout`).<br>- **E4 (Callback trùng lặp nhiều lần):** `Order.confirmOnlinePayment(...)` kiểm tra `paymentStatus == PAID` và thoát an toàn (Idempotent), không phát trùng sự kiện. |

#### Đặc tả UC10: Lập Phiếu Nhập Kho ERP & Tính Giá Vốn Bình Quân Gia Quyền (WAC)

| Mục đặc tả | Nội dung chi tiết |
| :--- | :--- |
| **Mã & Tên Use Case** | `UC10` — Lập phiếu nhập kho ERP (`AdminController.createStockImport` $\rightarrow$ `StockImportService.createStockImport`) |
| **Tác nhân (Actors)** | Quản trị viên / Thủ kho (`ROLE_ADMIN`). |
| **Tiền điều kiện (Preconditions)** | Quản trị viên đã xác thực JWT với quyền `ROLE_ADMIN`; phiếu nhập có tên nhà cung cấp và ít nhất 1 dòng biến thể với `quantity > 0`, `unitCost >= 1000`. |
| **Hậu điều kiện (Postconditions)** | Chứng từ `StockImport` và các dòng bất biến `StockImportItem` được lưu vào CSDL; từng `ProductVariant` được cộng tồn kho và cập nhật `costPrice` theo công thức bình quân gia quyền. |
| **Luồng sự kiện chính (Main Flow)** | 1. Admin gửi `CreateStockImportRequest` (nhà cung cấp, ghi chú, danh sách mặt hàng nhập).<br>2. `StockImport.createReceipt(...)` (GRASP Creator) kiểm tra tên nhà cung cấp và sinh mã phiếu `NK-yyMMdd-xxxx`.<br>3. Với từng dòng nhập, hệ thống khóa dòng `ProductVariant` (`findByIdForUpdate`) và gọi `variant.importStock(qty, unitCost)`.<br>4. `ProductVariant` tự tính lại giá vốn bình quân gia quyền: `costPrice = (currentStock * oldCost + qty * unitCost) / (currentStock + qty)` (làm tròn 2 chữ số thập phân `HALF_UP`) và tăng `stock`.<br>5. Khởi tạo `StockImportItem` (tự tính `subtotal = qty * unitCost`) và đưa vào `stockImport.addItem(item)` để cộng dồn `totalCost`.<br>6. Lưu chứng từ `StockImport` và trả về `StockImportResponseDto`. |
| **Luồng ngoại lệ (Exception Flows)** | - **E1 (Biến thể không tồn tại):** Ném `ResourceNotFoundException(VARIANT_NOT_FOUND)` $\rightarrow$ Rollback toàn bộ phiếu nhập.<br>- **E2 (Số lượng $\le 0$ hoặc giá vốn âm):** `ProductVariant.importStock()` / `StockImportItem` ném `BusinessException` $\rightarrow$ Rollback. |

#### Đặc tả UC08 & UC11: Chuyển Trạng Thái Vòng Đời Đơn Hàng & Hủy Đơn Hoàn Kho

| Mục đặc tả | Nội dung chi tiết |
| :--- | :--- |
| **Mã & Tên Use Case** | `UC08` / `UC11` — Duyệt trạng thái đơn hàng & Hủy đơn (`OrderService.updateAdminOrderStatus` / `cancelMyOrder`) |
| **Tác nhân (Actors)** | Thành viên (`Customer` — chỉ được hủy đơn `PENDING` của chính mình) hoặc Quản trị viên (`Admin` — duyệt toàn bộ vòng đời). |
| **Tiền điều kiện (Preconditions)** | Đơn hàng tồn tại; trạng thái đích nằm trong tập `OrderStatus.allowedNextStatuses()` của trạng thái hiện tại. |
| **Hậu điều kiện (Postconditions)** | Trạng thái đơn, mốc thời gian tương ứng (`confirmedAt` / `shippingAt` / `completedAt` / `cancelledAt`) và `paymentStatus` được cập nhật nhất quán; nếu `CANCELLED` thì hoàn tồn kho + hoàn lượt Voucher; các Observer nhận được sự kiện `OrderStatusChangedEvent`. |
| **Luồng sự kiện chính (Main Flow)** | 1. Tác nhân gửi yêu cầu đổi trạng thái hoặc hủy đơn.<br>2. Nếu là Khách hàng, `order.cancelByCustomer(currentUser, reason)` kiểm tra quyền sở hữu `ensureOwnedBy` và điều kiện `status == PENDING`.<br>3. `order.transitionTo(targetStatus, reason)` kiểm tra `status.canTransitionTo(targetStatus)` rồi gọi đa hình `targetStatus.applyEntryEffects(...)`.<br>4. Nếu đích là `COMPLETED`: đóng dấu `completedAt` và chuyển `paymentStatus = PAID`. Nếu đích là `CANCELLED`: đóng dấu `cancelledAt`, đổi `PAID` $\rightarrow$ `REFUNDED` và gọi `OrderItem::releaseReservedStock` hoàn tồn kho cho từng biến thể; `OrderService` gọi `voucher.restoreUsage()` nếu đơn có gắn mã giảm giá.<br>5. Lưu `Order` và phát `OrderStatusChangedEvent` để `NotificationService` tạo thông báo in-app và `EmailService` gửi email hóa đơn bất đồng bộ (khi `COMPLETED`). |
| **Luồng ngoại lệ (Exception Flows)** | - **E1 (Chuyển trạng thái lùi hoặc từ trạng thái kết thúc `COMPLETED` / `CANCELLED`):** `Order.transitionTo()` ném `BusinessException(ORDER_STATUS_INVALID)`.<br>- **E2 (Khách hàng hủy đơn của người khác):** `Order.ensureOwnedBy()` ném `ForbiddenException(FORBIDDEN)`.<br>- **E3 (Khách hàng hủy đơn đã sang `PROCESSING` / `SHIPPING`):** Ném `BusinessException(CANNOT_CANCEL_ORDER)`. |

---

## 3. Sơ Đồ Hoạt Động Quy Trình Nghiệp Vụ (Activity Diagrams)

### 3.1. Sơ Đồ Hoạt Động — Quy Trình Đặt Hàng, Áp Mã Voucher & Thanh Toán Đa Hình

```mermaid
flowchart TD
    Start(["Bắt đầu: Khách hàng gửi yêu cầu Đặt hàng"]) --> ValidateReq["Kiểm tra dữ liệu đầu vào (@Valid CreateOrderRequest)"]
    ValidateReq --> SyncUser{"Đã đăng nhập?"}
    SyncUser -- "Có" --> AttachProfile["Bổ sung SĐT nếu trống & Đồng bộ địa chỉ vào User Aggregate"]
    SyncUser -- "Không (Guest)" --> InitOrder["Order.generateOrderCode() & Khởi tạo Order (PENDING, UNPAID)"]
    AttachProfile --> InitOrder

    InitOrder --> LoopItem["Duyệt từng mặt hàng: Khóa bi quan ProductVariant (FOR UPDATE)"]
    LoopItem --> CheckSale{"Biến thể đang mở bán\n& đủ tồn kho?"}
    CheckSale -- "Không" --> RollbackErr(["Ném BusinessException & Rollback giao dịch"])
    CheckSale -- "Có" --> Deduct["variant.deductStock(qty) & Tạo bản chụp bất biến OrderItem"]
    Deduct --> MoreItems{"Còn mặt hàng\ntrong giỏ?"}
    MoreItems -- "Còn" --> LoopItem
    MoreItems -- "Hết" --> CalcBase["order.recalculateTotals(shippingFee, 0)"]

    CalcBase --> HasVoucher{"Có nhập mã\nVoucher?"}
    HasVoucher -- "Không" --> SaveOrder["Lưu Order & Xóa giỏ hàng tạm (nếu là Thành viên)"]
    HasVoucher -- "Có" --> LockVoucher["Khóa dòng Voucher (FOR UPDATE) & voucher.validateApplicable()"]
    LockVoucher --> VoucherValid{"Voucher hợp lệ?"}
    VoucherValid -- "Không" --> RollbackErr
    VoucherValid -- "Có" --> CalcDisc["DiscountStrategyFactory -> strategy.calculateDiscount()"]
    CalcDisc --> ConsumeVoucher["voucher.consumeUsage() & order.recalculateTotals(shippingFee, discount)"]
    ConsumeVoucher --> SaveOrder

    SaveOrder --> SelectPay["PaymentStrategyFactory.getStrategy(paymentMethod)"]
    SelectPay --> InitPay["paymentStrategy.initiatePayment(order, clientIp)"]
    InitPay --> NeedRedirect{"requiresRedirect() == true?\n(Cổng VNPay)"}
    NeedRedirect -- "Có" --> ReturnUrl(["Trả về OrderResponseDto kèm paymentUrl sang cổng VNPay"])
    NeedRedirect -- "Không (COD / Chuyển khoản)" --> ReturnSuccess(["Trả về OrderResponseDto xác nhận đặt hàng thành công"])
```

---

### 3.2. Sơ Đồ Hoạt Động — Quy Trình Nhập Kho ERP & Tính Giá Vốn Bình Quân (WAC)

```mermaid
flowchart TD
    Start(["Bắt đầu: Admin gửi Phiếu nhập kho (CreateStockImportRequest)"]) --> CreateReceipt["StockImport.createReceipt(supplierName, note, creatorEmail)"]
    CreateReceipt --> ValidSupplier{"Tên nhà cung cấp\nhợp lệ?"}
    ValidSupplier -- "Trống" --> ThrowInvalid(["Ném BusinessException(INVALID_INPUT)"])
    ValidSupplier -- "Hợp lệ" --> NextLine["Lấy dòng nhập tiếp theo & Khóa dòng ProductVariant (FOR UPDATE)"]

    NextLine --> CalcWac["variant.importStock(quantity, unitCost):\nTính lại giá vốn bình quân gia quyền (WAC) & Cộng tồn kho"]
    CalcWac --> CreateLine["Khởi tạo StockImportItem bất biến (tự tính subtotal = qty * unitCost)"]
    CreateLine --> AddToReceipt["stockImport.addItem(item) -> Tự động cộng dồn totalCost"]
    AddToReceipt --> HasMore{"Còn dòng mặt hàng\ntrong phiếu?"}
    HasMore -- "Còn" --> NextLine
    HasMore -- "Hết" --> PersistReceipt["Lưu StockImport (Cascade toàn bộ StockImportItem) & Commit"]
    PersistReceipt --> Done(["Kết thúc: Trả về StockImportResponseDto"])
```

---

## 4. Thiết Kế Kiến Trúc & Sơ Đồ Lớp (OOD — Architecture & Class Diagrams)

### 4.1. Sơ Đồ Kiến Trúc Phân Tầng Giàu Nghiệp Vụ (Rich Layered Architecture)

```mermaid
flowchart TB
    subgraph Presentation["Tầng Giao Tiếp API (Presentation Layer — 11 REST Controllers)"]
        Controllers["AuthController | CatalogController | CartController | OrderController\nPaymentController | AccountController | AdminController | NotificationController..."]
        DTOs["Typed Request / Response DTOs (@Valid) + GlobalExceptionHandler"]
    end

    subgraph Application["Tầng Điều Phối Ứng Dụng (Application Services & Facades)"]
        StorefrontFacade["CatalogService (Storefront Facade)"]
        AdminFacade["AdminManagementService (Admin Facade)"]
        AppServices["OrderService | PaymentService | AuthService | CartService\nAccountService | StockImportService | ProductStatsService | AnalyticsService"]
        Mappers["Pure Mappers: OrderMapper | CatalogMapper | UserMapper | StockImportMapper"]
    end

    subgraph Domain["Tầng Miền Nghiệp Vụ & Mẫu Đa Hình (Rich Domain Model & Patterns)"]
        Aggregates["Aggregate Roots & Entities (21 @Entity — Zero Public Setters):\nProduct, ProductVariant, Category, Order, OrderItem, Voucher, Cart, User, StockImport..."]
        Strategies["Strategy + Factory + DIP Ports:\nDiscountStrategy | PaymentStrategy | VnPayUrlGenerator | OtpService | GoogleTokenVerifier"]
        Events["Domain Events & Exceptions:\nOrderStatusChangedEvent | ProductVariantRemovedEvent | DomainException Hierarchy"]
    end

    subgraph Infrastructure["Tầng Hạ Tầng Kỹ Thuật (Infrastructure & Persistence)"]
        Repos["21 Spring Data JpaRepository Interfaces (Pessimistic Locking)"]
        Adapters["VnPayGatewayAdapter | InMemoryOtpService | GoogleJwtPayloadVerifier | EmailService (Async SMTP)"]
    end

    Controllers --> DTOs
    Controllers --> StorefrontFacade
    Controllers --> AdminFacade
    Controllers --> AppServices
    AppServices --> Mappers
    StorefrontFacade --> Domain
    AdminFacade --> Domain
    AppServices --> Domain
    AppServices --> Repos
    Adapters -. "Thực thi DIP Ports" .-> Strategies
```

---

### 4.2. Sơ Đồ Lớp Mô Hình Miền Cốt Lõi (Domain Class Diagram)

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
        +findColorByName(String) Optional~ProductColor~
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
        +addUniqueImageUrl(String) void
        +findVariantByIdOrSizeName(Long, String) Optional~ProductVariant~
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
        +cancelUnpaidCheckout(User, String) void
        +ensurePayableBy(User, String) void
        +recalculateTotals(BigDecimal, BigDecimal) void
        +confirmOnlinePayment() void
        +confirmOnlinePayment(BigDecimal) void
        +resolveConfirmedAt() LocalDateTime
        +resolveShippingAt() LocalDateTime
        +resolveCompletedAt() LocalDateTime
        +resolveCancelledAt() LocalDateTime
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
        ~releaseReservedStock() void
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
        +resolvePhase(LocalDateTime) VoucherPhase
        +validateApplicable(BigDecimal, LocalDateTime) void
        +consumeUsage() void
        +restoreUsage() void
        +updateUsageLimit(Integer) void
        +updateDetails(...) void
    }

    class Cart {
        -User user
        -List~CartItem~ items
        +addOrIncreaseVariant(ProductVariant, int) CartItem
        +syncVariant(ProductVariant, int, int) void
        +updateItemQuantity(Long, int) void
        +removeItemById(Long) void
        +removeItemsByVariantId(Long) boolean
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
        +updateAddress(...) UserAddress
        +findOwnedAddress(Long) UserAddress
        +removeAddress(UserAddress) void
        +lockAccount() void
        +unlockAccount() void
    }

    class UserAddress {
        -String recipientName
        -String phone
        -String fullAddress
        -boolean isDefault
        +composeFullAddress(...)$ String
        +updateDetails(...) void
        +rebalanceDefaultAmong(List~UserAddress~, boolean) void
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
    BaseEntity <|-- UserAddress
    BaseEntity <|-- Review

    Category o-- "0..*" Category : parent / children
    Category "1" <-- "0..*" Product : belongs to
    Product "1" *-- "1..*" ProductColor : owns
    ProductColor "1" *-- "1..*" ProductVariant : owns
    Order "1" *-- "1..*" OrderItem : owns snapshot
    OrderItem "0..*" --> "0..1" ProductVariant : references
    StockImport "1" *-- "1..*" StockImportItem : owns snapshot
    StockImportItem "0..*" --> "1" ProductVariant : updates WAC
    User "1" *-- "0..*" UserAddress : owns address book
    User "1" <-- "0..*" Order : places
    User "1" <-- "0..*" Review : writes
    Product "1" <-- "0..*" Review : receives
```

---

### 4.3. Sơ Đồ Lớp Các Mẫu Thiết Kế, Cổng Trừu Tượng DIP & Cây Ngoại Lệ (Design Patterns & DIP Class Diagram)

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

    class VnPaySignatureVerifier {
        <<interface>>
        +verifyCallbackSignature(Map) void
    }

    class VnPayGatewayAdapter {
        -VnPayConfig vnPayConfig
        +createVnPayPaymentUrl(Order, String) String
        +verifyCallbackSignature(Map) void
    }

    class PaymentService {
        -VnPaySignatureVerifier vnPaySignatureVerifier
        +verifyVnPayCallback(Map) VnPayCallbackResult
        +markDirectPaymentSuccess(String, String, String) VnPayCallbackResult
    }

    class PaymentStrategyFactory {
        -Map~PaymentMethod, PaymentStrategy~ strategies
        +getStrategy(PaymentMethod) PaymentStrategy
    }

    class OtpService {
        <<interface>>
        +getExpirySeconds() int
        +issueOtp(OtpPurpose, String) String
        +verifyAndConsumeOtp(OtpPurpose, String, String) void
    }

    class InMemoryOtpService {
        -Map~OtpKey, OtpEntry~ otpStore
        +issueOtp(OtpPurpose, String) String
        +verifyAndConsumeOtp(OtpPurpose, String, String) void
    }

    class GoogleTokenVerifier {
        <<interface>>
        +verifyAndExtractProfile(String) GoogleUserProfile
    }

    class GoogleJwtPayloadVerifier {
        +verifyAndExtractProfile(String) GoogleUserProfile
    }

    class AuthService {
        -OtpService otpService
        -GoogleTokenVerifier googleTokenVerifier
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
    VnPayUrlGenerator <|.. VnPayGatewayAdapter : implements
    VnPaySignatureVerifier <|.. VnPayGatewayAdapter : implements
    PaymentService --> VnPaySignatureVerifier : depends on (DIP)

    AuthService --> OtpService : depends on (DIP)
    AuthService --> GoogleTokenVerifier : depends on (DIP)
    OtpService <|.. InMemoryOtpService : implements
    GoogleTokenVerifier <|.. GoogleJwtPayloadVerifier : implements

    DomainException <|-- BusinessException
    DomainException <|-- ResourceNotFoundException
    DomainException <|-- ForbiddenException
    DomainException <|-- UnauthorizedException
```

---

## 5. Bộ Sơ Đồ Tuần Tự Tương Tác Đối Tượng (4 Sequence Diagrams)

### 5.1. Sequence Diagram 1 — Luồng Đặt Hàng, Khóa Bi Quan & Thanh Toán Đa Hình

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

### 5.2. Sequence Diagram 2 — Luồng Xác Nhận Callback VNPay & Phát Sự Kiện Observer

```mermaid
sequenceDiagram
    autonumber
    actor VnPay as Cổng VNPay / Trình duyệt
    participant PC as PaymentController
    participant PS as PaymentService
    participant VGA as VnPayGatewayAdapter
    participant O as Order
    participant OS_Enum as OrderStatus.PROCESSING
    participant Bus as ApplicationEventPublisher
    participant NS as NotificationService
    participant ES as EmailService

    VnPay->>PC: GET /api/payment/vnpay/callback?vnp_TxnRef=...&vnp_SecureHash=...
    PC->>PS: verifyVnPayCallback(queryParams)
    PS->>VGA: verifyCallbackSignature(queryParams) [HMAC-SHA512]
    VGA-->>PS: Hợp lệ (hoặc ném VNPAY_SIGNATURE_INVALID)

    alt Chữ ký khớp & vnp_ResponseCode == "00"
        PS->>O: confirmOnlinePayment(paidAmount)
        O->>O: Kiểm tra paidAmount == totalAmount & paymentStatus = PAID
        O->>OS_Enum: transitionTo(PROCESSING, null) -> applyEntryEffects()
        OS_Enum->>O: onEnterProcessing(now) [ghi confirmedAt]
        PS->>Bus: publishEvent(OrderStatusChangedEvent(order, PROCESSING))
        Bus->>NS: @EventListener onOrderStatusChanged(event)
        NS->>NS: Lưu Notification("Đơn hàng đang chuẩn bị")
        Bus->>ES: @EventListener onOrderStatusChanged(event)
    end

    PS-->>PC: VnPayCallbackResult(success, orderCode, transactionNo)
    PC-->>VnPay: 200 OK ApiResponse<VnPayCallbackResult>
```

---

### 5.3. Sequence Diagram 3 — Luồng Nhập Kho ERP & Tự Động Tính Giá Vốn Bình Quân (WAC)

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Quản trị viên (Admin)
    participant AC as AdminController
    participant AMS as AdminManagementService
    participant SIS as StockImportService
    participant SI as StockImport
    participant PV as ProductVariant
    participant SII as StockImportItem
    participant Repo as StockImportRepository

    Admin->>AC: POST /api/admin/stock-imports (CreateStockImportRequest)
    AC->>AMS: createStockImport(request)
    AMS->>SIS: createStockImport(request)
    SIS->>SI: StockImport.createReceipt(supplierName, note, creatorEmail)
    SI-->>SIS: stockImport (mã NK-yyMMdd-xxxx)

    loop Với từng biến thể nhập kho
        SIS->>PV: findByIdForUpdate(variantId) [Pessimistic Lock]
        SIS->>PV: importStock(quantity, unitCost)
        Note over PV: Tính WAC = (oldStock*oldCost + qty*unitCost) / newStock\nvà tăng stock += quantity
        SIS->>SII: StockImportItem.builder(variant, quantity, unitCost).build()
        Note over SII: Tự tính subtotal = quantity * unitCost
        SIS->>SI: addItem(importItem)
        SI->>SI: recalculateTotalCost()
    end

    SIS->>Repo: save(stockImport)
    Repo-->>SIS: savedStockImport
    SIS-->>AMS: StockImportResponseDto
    AMS-->>AC: StockImportResponseDto
    AC-->>Admin: 200 OK ApiResponse<StockImportResponseDto>
```

---

### 5.4. Sequence Diagram 4 — Luồng Hủy Đơn Hàng, Tự Động Hoàn Kho & Hoàn Lượt Voucher

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Thành viên (Customer)
    participant OC as OrderController
    participant OS as OrderService
    participant O as Order
    participant CancelEnum as OrderStatus.CANCELLED
    participant OI as OrderItem
    participant PV as ProductVariant
    participant V as Voucher
    participant Bus as ApplicationEventPublisher

    Customer->>OC: PUT /api/orders/{code}/cancel (CancelOrderRequest)
    OC->>OS: cancelMyOrder(code, reason)
    OS->>O: cancelByCustomer(currentUser, reason)
    O->>O: ensureOwnedBy(currentUser) & kiểm tra status == PENDING
    O->>CancelEnum: transitionTo(CANCELLED, reason) -> applyEntryEffects()
    CancelEnum->>O: onEnterCancelled(now, reason)

    loop Với từng OrderItem trong đơn
        O->>OI: releaseReservedStock()
        OI->>PV: restoreStock(quantity)
    end

    opt Đơn hàng có áp dụng Voucher
        OS->>V: restoreUsage()
        Note over V: Giảm usedCount -= 1;\nKích hoạt lại ACTIVE nếu chưa hết hạn
    end

    OS->>Bus: publishEvent(OrderStatusChangedEvent(savedOrder, CANCELLED))
    OS-->>OC: OrderResponseDto (status = CANCELLED)
    OC-->>Customer: 200 OK ApiResponse<OrderResponseDto>
```

---

## 6. Sơ Đồ Máy Trạng Thái Nghiệp Vụ (State Machine Diagrams)

### 6.1. Máy Trạng Thái Vòng Đời Đơn Hàng (`OrderStatus`)

```mermaid
stateDiagram-v2
    [*] --> PENDING : Khởi tạo đơn hàng (Order.builder)

    PENDING --> PROCESSING : Admin xác nhận / VNPay callback thành công\n[confirmOnlinePayment() / enterProcessing()]
    PENDING --> CANCELLED : Khách hủy hoặc Admin hủy\n[releaseReservedStock() + restoreUsage()]

    PROCESSING --> SHIPPING : Bàn giao đơn vị vận chuyển\n[enterShipping() -> ghi shippingAt]
    PROCESSING --> CANCELLED : Admin hủy đơn\n[releaseReservedStock() + REFUNDED nếu PAID]

    SHIPPING --> COMPLETED : Giao hàng thành công\n[enterCompleted() -> PAID, phát Event gửi Email + Notification]
    SHIPPING --> CANCELLED : Giao thất bại / Hoàn hàng\n[releaseReservedStock() + REFUNDED nếu PAID]

    COMPLETED --> [*]
    CANCELLED --> [*]
```

---

### 6.2. Máy Trạng Thái Vòng Đời Chiến Dịch Mã Giảm Giá (`VoucherStatus`)

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED : Tạo chiến dịch có startDate > hiện tại\n[Voucher.createCampaign()]
    [*] --> ACTIVE : Tạo chiến dịch có hiệu lực ngay

    SCHEDULED --> ACTIVE : Đến thời điểm startDate hoặc Admin bấm START_NOW\n[startNow() / consumeUsage()]
    SCHEDULED --> CANCELLED : Admin hủy chiến dịch\n[cancel()]

    ACTIVE --> EXPIRED : Quá hạn endDate, chạm trần usageLimit hoặc END_EARLY\n[consumeUsage() / endEarly()]
    ACTIVE --> CANCELLED : Admin hủy chiến dịch\n[cancel()]

    EXPIRED --> ACTIVE : Khách hủy đơn hoàn lượt khi chưa quá endDate\n[restoreUsage()]

    CANCELLED --> [*]
```

---

## 7. Bộ Câu Hỏi – Đáp Bảo Vệ Vấn Đáp Chuyên Sâu Môn OOSD (Theo Nguyên Lý & Từng Sơ Đồ UML)

### 7.1. Nhóm câu hỏi về Tư duy Hướng đối tượng, SOLID, GRASP & Design Patterns

1. ***"Tại sao dự án của em là Hướng đối tượng thực sự chứ không phải lập trình thủ tục trên Spring Boot?"***
   - **Trả lời:** Trong đồ án này, tầng `Service` chỉ đóng vai trò **Application Coordinator** (quản lý giao dịch `@Transactional`, khóa dòng CSDL, phát sự kiện), còn **logic nghiệp vụ cốt lõi và bảo vệ bất biến nằm trong chính 21 Domain Entity (Rich Domain Model)**: toàn bộ thực thể không có `public setter`; `ProductVariant` tự tính giá vốn bình quân gia quyền (WAC) và chặn âm kho; `Order` tự tính tổng tiền, đối chiếu số tiền thanh toán online và kiểm soát máy trạng thái; `OrderItem` là bản ghi lịch sử bất biến tự hoàn kho khi hủy đơn; `User` là Aggregate Root kiểm soát tính duy nhất của địa chỉ mặc định; `Category` tự duyệt đệ quy cây danh mục.
2. ***"Nếu thầy yêu cầu thêm loại khuyến mãi 'Mua từ 1 triệu giảm tối đa phí ship' hoặc thêm cổng thanh toán MoMo thì em sửa ở đâu?"***
   - **Trả lời:** Nhờ áp dụng **Strategy + Registry Factory** theo nguyên lý **Open/Closed (OCP)** và **Dependency Inversion (DIP)**, em chỉ cần khai báo thêm hằng trong `enum` (cùng quy tắc `validateTerms()` / `formatBenefit()` nếu là `DiscountType`) và tạo một lớp `@Component` mới thực thi `DiscountStrategy` hoặc `PaymentStrategy`. Spring tự động đăng ký lớp mới vào `EnumMap` của Factory mà **không cần sửa lại `OrderService` hay Factory cũ**.
3. ***"Tại sao khi đơn hàng chuyển trạng thái hoàn tất, `OrderService` không gọi thẳng `EmailService.sendEmail()`?"***
   - **Trả lời:** Để đảm bảo **Low Coupling (GRASP)** và **Single Responsibility (SOLID)** thông qua **Observer Pattern**: `OrderService` và `PaymentService` chỉ phát sự kiện bất biến `OrderStatusChangedEvent`, còn `NotificationService` và `EmailService` tự đăng ký `@EventListener` độc lập. Nếu sau này thêm tích hợp cộng điểm thành viên hoặc bắn tin nhắn Zalo OA, `OrderService` hoàn toàn không phải sửa đổi.
4. ***"Ngoài `BaseEntity` và `DomainException`, tại sao em không cho `Admin` và `Customer` kế thừa từ `User`, hoặc `PercentVoucher` kế thừa từ `Voucher`?"***
   - **Trả lời:** Đồ án vận dụng nguyên lý kinh điển của Gang of Four: **Ưu tiên Hợp thành hơn Kế thừa (*Favor Composition over Inheritance*)**. Nếu tách `Admin` và `Customer` thành hai lớp kế thừa riêng biệt trong CSDL, khi nâng quyền tài khoản sẽ phải xóa bản ghi cũ tạo bản ghi mới làm gãy khóa ngoại lịch sử đơn hàng; việc gắn thuộc tính `Role` giúp thay đổi vai trò linh hoạt mà bảo toàn định danh (`Identity`). Tương tự, với `Voucher` và `Order`, phần thuật toán biến đổi được tách sang `DiscountStrategy`, `PaymentStrategy` và máy trạng thái `OrderStatus` giúp mở rộng linh hoạt theo nguyên lý **OCP** mà không làm phình to cây kế thừa JPA.
5. ***"Tại sao trong gói `dto` lại dùng `@Data` (có setter) trong khi gói `domain.entity` tuyệt đối cấm public setter?"***
   - **Trả lời:** Theo kiến trúc phân tầng của Martin Fowler (*Patterns of Enterprise Application Architecture*), **DTO (Data Transfer Object)** chỉ là cấu trúc vận chuyển dữ liệu tuần tự hóa JSON ở biên mạng (không mang trạng thái sống của miền nghiệp vụ), cần setter/constructor cho bộ giải mã Jackson và kiểm tra cú pháp `@Valid`. Ngược lại, **Domain Entity** đại diện cho các đối tượng nghiệp vụ có vòng đời và bất biến nội tại (như số dư kho, trạng thái đơn, giá vốn), nên bắt buộc khóa kín `setter` để không ai có thể làm hỏng dữ liệu từ bên ngoài.
6. ***"Tại sao khi hủy đơn hàng, việc hoàn tồn kho nằm bên trong thực thể `Order`, còn việc hoàn lượt sử dụng `Voucher` lại nằm ở `OrderService`?"***
   - **Trả lời:** Thiết kế này tuân thủ ranh giới **Aggregate** trong Domain-Driven Design (DDD): `Order` chứa trực tiếp danh sách thành phần `OrderItem` (quan hệ Composition), và `OrderItem` giữ tham chiếu tới `ProductVariant` nên `Order` đủ thông tin để ủy quyền hoàn kho. Ngược lại, `Order` và `Voucher` là **hai Aggregate độc lập** (chỉ liên kết lỏng qua chuỗi `voucherCode` thay vì khóa cứng thực thể `Voucher`), nên việc điều phối tính nhất quán giữa hai Aggregate khác nhau thuộc trách nhiệm của tầng điều phối `OrderService`.
7. ***"Nếu hệ thống mở rộng lên nhiều server (Scale-out), cần lưu OTP trên Redis, xác thực chữ ký RSA thật từ Google JWKS, hoặc lọc 100.000 sản phẩm dưới CSDL thì kiến trúc hiện tại đáp ứng thế nào?"***
   - **Trả lời:**
     - Với OTP & Google OAuth: `AuthService` chỉ phụ thuộc vào hai cổng trừu tượng `OtpService` và `GoogleTokenVerifier` (**DIP & Adapter Pattern**). Khi lên Production, chỉ cần bổ sung `RedisOtpService` và `GoogleJwksTokenVerifier` mà không sửa bất kỳ dòng code nào của `AuthService`.
     - Với bộ lọc danh mục lớn: Hiện tại quy mô dữ liệu cửa hàng thời trang vừa phải nên lọc qua Stream để tận dụng trực tiếp hành vi hướng đối tượng trên Domain (`getEffectivePrice()`, `belongsToRoot()`). Khi mở rộng quy mô lớn, tầng Repository có thể bổ sung `JpaSpecificationExecutor<Product>` theo **Specification Pattern** mà vẫn giữ nguyên giao diện của `CatalogService` Facade.

---

### 7.2. Nhóm câu hỏi bảo vệ trực tiếp trên từng loại Sơ đồ UML

8. **Use Case Diagram:** ***"Phân biệt quan hệ `<<include>>` và `<<extend>>` trong sơ đồ đặt hàng `UC03` của em?"***
   - **Trả lời:**
     - `<<include>>` dùng cho hành vi **bắt buộc luôn luôn thực thi** mỗi khi ca sử dụng cơ sở chạy, nên mũi tên đi **từ Use Case gốc sang Use Case bị bao hàm**: ví dụ `UC03 (Đặt hàng)` `<<include>>` `UC3A (Kiểm tra mở bán & Trừ tồn kho biến thể)` — mọi đơn hàng đều bắt buộc kiểm tra và trừ kho.
     - `<<extend>>` dùng cho hành vi **tùy chọn có điều kiện**, nên mũi tên đi **từ Use Case mở rộng chĩa ngược vào Use Case gốc**: ví dụ `UC3B (Áp dụng mã giảm giá Voucher)` và `UC3C (Thanh toán trực tuyến VNPay)` `<<extend>>` `UC03`, vì khách có thể đặt hàng COD không dùng mã giảm giá mà đơn hàng vẫn hợp lệ.
9. **Class Diagram:** ***"Tại sao giữa `Order` – `OrderItem` em vẽ hình thoi đặc (Composition `*--`), còn giữa `Category` cha – con em vẽ hình thoi rỗng (Aggregation `o--`), và giữa `OrderItem` – `ProductVariant` là mũi tên liên kết (`-->`)?"***
   - **Trả lời:**
     - `Order *-- OrderItem` (và `Product *-- ProductColor *-- ProductVariant`, `User *-- UserAddress`) là **Composition (Hợp thành chặt)**: vòng đời phần tử con phụ thuộc tuyệt đối vào Aggregate cha (`cascade = CascadeType.ALL, orphanRemoval = true`); xóa `Order` thì các dòng `OrderItem` không còn ý nghĩa tồn tại độc lập.
     - `Category o-- Category` biểu diễn cấu trúc đệ quy **Composite Pattern** (danh mục cha tập hợp các danh mục con).
     - `OrderItem --> ProductVariant` chỉ là **Association một chiều (Liên kết tham chiếu)**: `OrderItem` đã lưu chụp cứng (`snapshot`) tên sản phẩm, màu, size, `sku`, `unitPrice`, `costPrice` tại thời điểm mua để dù sau này sản phẩm đổi giá thì hóa đơn lịch sử vẫn bất biến.
10. **Sequence Diagram:** ***"Trong Sequence Diagram Đặt hàng và Callback VNPay, nếu 2 khách cùng bấm mua 1 chiếc áo cuối cùng hoặc cổng VNPay bắn callback 2 lần liên tiếp thì điều gì xảy ra?"***
    - **Trả lời:**
      - Khi 2 khách cùng đặt chiếc áo cuối cùng: bước `findByIdForUpdate(variantId)` sử dụng khóa bi quan `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) xếp hàng giao dịch tại CSDL; giao dịch đầu trừ `stock` về `0`, giao dịch thứ hai vào `variant.deductStock(qty)` thấy `stock < qty` sẽ ném `BusinessException(INSUFFICIENT_STOCK)` và rollback an toàn, chống bán lố (*Overselling*).
      - Khi VNPay gọi callback 2 lần hoặc bị giả mạo tham số tiền: `VnPayGatewayAdapter` kiểm chứng chữ ký số HMAC-SHA512 trước, sau đó `Order.confirmOnlinePayment(paidAmount)` kiểm tra khớp `paidAmount == totalAmount` và kiểm tra tính **lũy đẳng (Idempotency)**: nếu `paymentStatus == PAID` thì thoát êm mà không chuyển trạng thái hay bắn trùng thông báo `OrderStatusChangedEvent` lần thứ hai.
11. **State Machine Diagram:** ***"Tại sao em cài đặt State Pattern bằng hằng `enum OrderStatus` đa hình kết hợp `StateTransitionTarget` thay vì tách thành 5 class `PendingState`, `ProcessingState`... rời bên ngoài?"***
    - **Trả lời:** Trong Java hiện đại, mỗi hằng của `enum` thực chất là một lớp con singleton kế thừa `OrderStatus` và ghi đè đa hình `allowedNextStatuses()` cùng `applyEntryEffects(...)`. Kết hợp với interface `StateTransitionTarget` được cài đặt ẩn (`private`) ngay trong `Order`, thiết kế này đạt trọn vẹn lợi ích đa hình của GoF State Pattern (loại bỏ `switch-case` trạng thái rải rác) đồng thời giữ kín các trường thời gian (`confirmedAt`, `shippingAt`, `completedAt`, `cancelledAt`) bên trong `Order`, không phải mở `public setter` cho các lớp State bên ngoài chọc vào.
12. **Facade Pattern:** ***"Tại sao `AdminController` gọi qua `AdminManagementService` (Facade), còn `BannerController` và `ContactController` lại gọi thẳng `BannerService` và `ContactService`?"***
    - **Trả lời:** Phân hệ ERP & Bán hàng cốt lõi (Sản phẩm, Biến thể, Danh mục, Màu/Size, Nhập kho WAC, Đơn hàng, Voucher, Khách hàng, Đánh giá, Thống kê) có sự liên kết chéo chặt chẽ nên được gom sau mặt tiền thống nhất `AdminManagementService` (**GoF Facade**) để giảm độ ghép nối cho `AdminController`. Trong khi đó, Banner quảng cáo và Liên hệ CSKH là hai module CMS/Hỗ trợ độc lập theo chiều dọc (*Vertical Slice*), mỗi module đều phục vụ cả endpoint công khai lẫn quản trị nên tách Controller – Service riêng giúp đảm bảo tính gắn kết cao (**High Cohesion**).
