package com.fashionshop.be;

import com.fashionshop.be.domain.entity.Banner;
import com.fashionshop.be.domain.entity.BaseEntity;
import com.fashionshop.be.domain.entity.Cart;
import com.fashionshop.be.domain.entity.CartItem;
import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Color;
import com.fashionshop.be.domain.entity.ContactMessage;
import com.fashionshop.be.domain.entity.Notification;
import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.OrderItem;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductImage;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.Size;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.domain.entity.StockImportItem;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.UserAddress;
import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.entity.Wishlist;
import com.fashionshop.be.domain.enums.BannerPosition;
import com.fashionshop.be.domain.enums.CustomerTier;
import com.fashionshop.be.domain.enums.DiscountType;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.VoucherPhase;
import com.fashionshop.be.domain.enums.VoucherStatus;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ForbiddenException;
import com.fashionshop.be.pattern.discount.DiscountStrategy;
import com.fashionshop.be.pattern.discount.DiscountStrategyFactory;
import com.fashionshop.be.pattern.discount.FixedAmountDiscountStrategy;
import com.fashionshop.be.pattern.discount.PercentageDiscountStrategy;
import com.fashionshop.be.pattern.payment.BankTransferPaymentStrategy;
import com.fashionshop.be.pattern.payment.CodPaymentStrategy;
import com.fashionshop.be.pattern.payment.PaymentInitResult;
import com.fashionshop.be.pattern.payment.PaymentStrategyFactory;
import com.fashionshop.be.pattern.payment.VnPayPaymentStrategy;
import com.fashionshop.be.service.OrderNotificationTemplates;
import com.fashionshop.be.service.SlugUtils;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OopDomainAndPatternTest {

    @Test
    void productVariantShouldEncapsulateWeightedCostImportAndStockDeduction() {
        ProductVariant variant = ProductVariant.builder()
                .sku("LUXE-DRESS-BLK-S")
                .price(new BigDecimal("1250000"))
                .costPrice(new BigDecimal("500000"))
                .stock(10)
                .build();

        // Import 10 more units at 700,000 -> weighted average cost = 600,000, stock = 20
        variant.importStock(10, new BigDecimal("700000"));
        assertEquals(20, variant.getStock());
        assertEquals(0, new BigDecimal("600000.00").compareTo(variant.getCostPrice()));

        // Deduct 5 units -> stock = 15
        variant.deductStock(5);
        assertEquals(15, variant.getStock());

        // Oversell should throw BusinessException
        assertThrows(BusinessException.class, () -> variant.deductStock(25));

        // Restore 3 units on order cancellation -> stock = 18
        variant.restoreStock(3);
        assertEquals(18, variant.getStock());

        // Encapsulated costPrice validation
        assertThrows(BusinessException.class, () -> variant.updateCostPrice(new BigDecimal("-1")));
        variant.updateCostPrice(new BigDecimal("650000"));
        assertEquals(0, new BigDecimal("650000").compareTo(variant.getCostPrice()));
    }

    @Test
    void buildersAndCollectionsShouldEnforceDomainInvariantsAndImmutability() {
        // Negative values through @Builder must be rejected immediately
        assertThrows(BusinessException.class, () -> ProductVariant.builder()
                .sku("BAD-STOCK")
                .stock(-5)
                .build());
        assertThrows(BusinessException.class, () -> ProductVariant.builder()
                .sku("BAD-COST")
                .costPrice(new BigDecimal("-100"))
                .build());
        assertThrows(BusinessException.class, () -> Order.builder()
                .orderCode("ORD-BAD")
                .recipientName("A")
                .recipientPhone("0901234567")
                .shippingAddress("HCM")
                .subtotal(new BigDecimal("-1000"))
                .build());
        assertThrows(BusinessException.class, () -> Voucher.builder()
                .code("BAD")
                .name("Bad Voucher")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("-5000"))
                .build());

        // Exposed @OneToMany collections must be unmodifiable outside the Aggregate/Entity
        Product product = Product.builder().name("Áo Blazer").slug("ao-blazer").basePrice(new BigDecimal("1000000")).build();
        ProductColor pc = ProductColor.builder().isActive(true).build();
        pc.addImage(ProductImage.builder().imageUrl("/img/1.jpg").displayOrder(0).build());
        product.addProductColor(pc);

        assertThrows(UnsupportedOperationException.class, () -> product.getProductColors().clear());
        assertThrows(UnsupportedOperationException.class, () -> pc.getImages().clear());
        assertThrows(UnsupportedOperationException.class, () -> pc.getVariants().clear());

        Order order = Order.builder()
                .orderCode("ORD-IMMUTABLE")
                .recipientName("B")
                .recipientPhone("0909999999")
                .shippingAddress("HN")
                .build();
        assertThrows(UnsupportedOperationException.class, () -> order.getItems().clear());
    }

    @Test
    void domainEntitiesShouldActAsInformationExpertsAndCompositeTree() {
        // 1. Category Composite tree traversal
        Category rootNu = Category.builder().name("Nữ").slug("nu").isActive(true).build();
        ReflectionTestUtils.setField(rootNu, "id", 1L);
        Category aoNu = Category.builder().name("Áo Nữ").slug("ao-nu").isActive(true).build();
        ReflectionTestUtils.setField(aoNu, "id", 2L);
        Category soMiNu = Category.builder().name("Áo Sơ Mi Nữ").slug("ao-so-mi-nu").isActive(true).build();
        ReflectionTestUtils.setField(soMiNu, "id", 3L);

        rootNu.addChild(aoNu);
        aoNu.addChild(soMiNu);

        assertTrue(soMiNu.belongsToRoot("nu"));
        assertFalse(soMiNu.belongsToRoot("nam"));
        assertEquals(Set.of(1L, 2L, 3L), rootNu.collectSubtreeIds());

        // 2. ProductVariant Information Expert effective price calculation
        Product product = Product.builder()
                .category(soMiNu)
                .name("Áo Sơ Mi Lụa")
                .slug("ao-so-mi-lua")
                .basePrice(new BigDecimal("1000000"))
                .discountPercent(20)
                .build();
        ProductColor pc = ProductColor.builder().isActive(true).build();
        ProductVariant defaultPriceVariant = ProductVariant.builder().sku("SM-S").price(BigDecimal.ZERO).build();
        ProductVariant customPriceVariant = ProductVariant.builder().sku("SM-XL").price(new BigDecimal("1200000")).build();
        pc.addVariant(defaultPriceVariant);
        pc.addVariant(customPriceVariant);
        product.addProductColor(pc);

        assertEquals(0, new BigDecimal("800000").compareTo(defaultPriceVariant.getEffectivePrice()));
        assertEquals(0, new BigDecimal("960000").compareTo(customPriceVariant.getEffectivePrice()));

        // 3. Review encapsulated moderation behaviors
        Review review = Review.builder().rating(5).comment("Đẹp xuất sắc").isVisible(true).build();
        assertThrows(BusinessException.class, () -> review.reply("   "));
        review.reply("  Cảm ơn quý khách!  ");
        assertEquals("Cảm ơn quý khách!", review.getAdminReply());
        review.toggleVisibility();
        assertFalse(review.isVisible());
    }

    @Test
    void discountStrategyFactoryAndPolymorphismShouldCalculateCorrectDiscounts() {
        DiscountStrategyFactory factory = new DiscountStrategyFactory(
                new PercentageDiscountStrategy(),
                new FixedAmountDiscountStrategy()
        );

        LocalDateTime now = LocalDateTime.now();
        Voucher percentVoucher = Voucher.builder()
                .code("LUXE10")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("10"))
                .maxDiscountAmount(new BigDecimal("80000"))
                .minOrderValue(new BigDecimal("500000"))
                .startDate(now.minusDays(1))
                .endDate(now.plusDays(10))
                .status(VoucherStatus.ACTIVE)
                .build();

        assertTrue(percentVoucher.isUsableAt(now));
        DiscountStrategy pctStrategy = factory.getStrategy(percentVoucher.getDiscountType());
        BigDecimal pctDiscount = pctStrategy.calculateDiscount(new BigDecimal("1200000"), percentVoucher);
        assertEquals(0, new BigDecimal("80000").compareTo(pctDiscount));

        Voucher fixedVoucher = Voucher.builder()
                .code("WELCOME50")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("50000"))
                .minOrderValue(new BigDecimal("200000"))
                .startDate(now.minusDays(1))
                .endDate(now.plusDays(10))
                .status(VoucherStatus.ACTIVE)
                .build();

        DiscountStrategy fixedStrategy = factory.getStrategy(fixedVoucher.getDiscountType());
        BigDecimal fixedDiscount = fixedStrategy.calculateDiscount(new BigDecimal("450000"), fixedVoucher);
        assertEquals(0, new BigDecimal("50000").compareTo(fixedDiscount));

        fixedVoucher.updateUsageLimit(1);
        fixedVoucher.consumeUsage();
        assertEquals(1, fixedVoucher.getUsedCount());
        assertEquals(VoucherStatus.EXPIRED, fixedVoucher.getStatus());
        assertFalse(fixedVoucher.isUsableAt(now));

        fixedVoucher.restoreUsage();
        assertEquals(0, fixedVoucher.getUsedCount());
        assertEquals(VoucherStatus.ACTIVE, fixedVoucher.getStatus());
        assertTrue(fixedVoucher.isUsableAt(now));
    }

    @Test
    void orderDomainPolymorphicStatePaymentResultAndEventShouldWorkCleanly() {
        Order order = Order.builder()
                .orderCode("ORD-2026-0001")
                .recipientName("Nguyễn Văn A")
                .recipientPhone("0901234567")
                .shippingAddress("123 Lê Lợi, Q.1, TP.HCM")
                .paymentMethod(PaymentMethod.VNPAY)
                .build();

        order.addItem(OrderItem.builder()
                .productName("Đầm Lụa Cổ V")
                .colorName("Đen")
                .sizeName("S")
                .sku("LUXE-01")
                .quantity(2)
                .unitPrice(new BigDecimal("600000"))
                .totalPrice(new BigDecimal("1200000"))
                .build());

        order.recalculateTotals(new BigDecimal("30000"), new BigDecimal("80000"));
        assertEquals(0, new BigDecimal("1150000").compareTo(order.getTotalAmount()));

        // Encapsulated online payment confirmation updates paymentStatus, status AND confirmedAt via polymorphic enum state
        order.confirmOnlinePayment();
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(OrderStatus.PROCESSING, order.getStatus());
        assertNotNull(order.getConfirmedAt());

        order.transitionTo(OrderStatus.SHIPPING, null);
        assertNotNull(order.getShippingAt());
        order.transitionTo(OrderStatus.COMPLETED, null);
        assertNotNull(order.getCompletedAt());

        // Terminal state cannot be cancelled
        assertThrows(BusinessException.class, () -> order.transitionTo(OrderStatus.CANCELLED, "Đổi ý"));

        // Non-null PaymentInitResult value object instead of raw null Strings
        PaymentStrategyFactory paymentFactory = new PaymentStrategyFactory(
                new CodPaymentStrategy(),
                new BankTransferPaymentStrategy()
        );
        PaymentInitResult codResult = paymentFactory.getStrategy(PaymentMethod.COD).initiatePayment(order, "127.0.0.1");
        assertNotNull(codResult);
        assertFalse(codResult.requiresRedirect());
        assertNull(codResult.redirectUrl());

        PaymentInitResult bankResult = paymentFactory.getStrategy(PaymentMethod.BANK_TRANSFER).initiatePayment(order, "127.0.0.1");
        assertNotNull(bankResult);
        assertFalse(bankResult.requiresRedirect());

        PaymentInitResult vnpRedirect = PaymentInitResult.redirectTo("https://sandbox.vnpayment.vn/pay");
        assertTrue(vnpRedirect.requiresRedirect());
        assertEquals("https://sandbox.vnpayment.vn/pay", vnpRedirect.redirectUrl());

        // Domain event record for Spring ApplicationEventPublisher Observer Pattern
        OrderStatusChangedEvent event = new OrderStatusChangedEvent(order, OrderStatus.COMPLETED);
        assertSame(order, event.order());
        assertEquals(OrderStatus.COMPLETED, event.newStatus());
    }

    @Test
    void skuNormalizerShouldStripVietnameseAccentsSafely() {
        assertEquals("41M8939-DEN-S", SlugUtils.toSkuCode("41M8939-Đen-S"));
        assertEquals("LX-01-DO-DO-XL", SlugUtils.toSkuCode("LX-01-Đỏ đô-XL"));
        assertEquals("ASM-01-NAU-SOCOLA-M", SlugUtils.toSkuCode("ASM-01 - Nâu socola - M"));
    }

    @Test
    void notificationMustExtendBaseEntityAndEncapsulateReadState() {
        assertTrue(BaseEntity.class.isAssignableFrom(Notification.class),
                "All 21 domain entities including Notification must inherit from BaseEntity");

        boolean hasLeakyNotificationSetters = java.util.Arrays.stream(Notification.class.getMethods())
                .anyMatch(m -> m.getName().equals("setRead") || m.getName().equals("setReadAt"));
        assertFalse(hasLeakyNotificationSetters, "Notification read state must only mutate via markAsRead()");

        Notification notification = Notification.builder()
                .title("Đơn hàng mới")
                .message("Đơn hàng đang xử lý")
                .type("ORDER_STATUS")
                .orderCode("ORD-01")
                .build();
        assertFalse(notification.isRead());
        assertNull(notification.getReadAt());
        notification.markAsRead();
        assertTrue(notification.isRead());
        assertNotNull(notification.getReadAt());
    }

    @Test
    void userContactMessageAndOrderShouldStrictlyHideInternalStateMutators() {
        User user = User.builder()
                .email("member@luxe.vn")
                .passwordHash("hashed")
                .fullName("Thành Viên LUXE")
                .build();
        assertThrows(UnsupportedOperationException.class, () -> user.getAddresses().clear(),
                "User.getAddresses() must return an unmodifiable view");

        boolean hasLeakyUserSetters = java.util.Arrays.stream(User.class.getMethods())
                .anyMatch(m -> m.getName().equals("setStatus")
                        || m.getName().equals("setRole")
                        || m.getName().equals("setAddresses"));
        assertFalse(hasLeakyUserSetters, "User status, role, and addresses must not expose raw setters");

        boolean hasLeakyContactSetters = java.util.Arrays.stream(ContactMessage.class.getMethods())
                .anyMatch(m -> m.getName().equals("setStatus")
                        || m.getName().equals("setAdminReply")
                        || m.getName().equals("setRepliedAt"));
        assertFalse(hasLeakyContactSetters, "ContactMessage reply state must only mutate via reply()");

        boolean hasPublicOrderEntryHelpers = java.util.Arrays.stream(Order.class.getMethods())
                .anyMatch(m -> m.getName().startsWith("apply") && m.getName().endsWith("Entry"));
        assertFalse(hasPublicOrderEntryHelpers,
                "Order must not expose public apply*Entry methods that bypass transitionTo()");
    }

    @Test
    void lineItemEntitiesShouldActAsInformationExpertsAndValidateQuantities() {
        OrderItem autoCalculatedOrderItem = OrderItem.builder()
                .productName("Áo Sơ Mi")
                .colorName("Trắng")
                .sizeName("M")
                .sku("ASM-TRG-M")
                .quantity(3)
                .unitPrice(new BigDecimal("450000"))
                .build();
        assertEquals(0, new BigDecimal("1350000").compareTo(autoCalculatedOrderItem.getTotalPrice()));

        assertThrows(BusinessException.class, () -> OrderItem.builder()
                .productName("Áo Lỗi")
                .colorName("Đen")
                .sizeName("S")
                .sku("BAD-OI")
                .quantity(0)
                .unitPrice(new BigDecimal("450000"))
                .build());

        StockImportItem autoCalculatedImportItem = StockImportItem.builder()
                .quantity(5)
                .unitCost(new BigDecimal("220000"))
                .build();
        assertEquals(0, new BigDecimal("1100000").compareTo(autoCalculatedImportItem.getSubtotal()));

        assertThrows(BusinessException.class, () -> StockImportItem.builder()
                .quantity(0)
                .unitCost(new BigDecimal("220000"))
                .build());

        assertThrows(BusinessException.class, () -> CartItem.builder()
                .quantity(0)
                .build());

        Product product = Product.builder()
                .name("Áo Polo")
                .slug("ao-polo")
                .basePrice(new BigDecimal("500000"))
                .discountPercent(10)
                .build();
        ProductColor pc = ProductColor.builder().isActive(true).build();
        ProductVariant variant = ProductVariant.builder().sku("POLO-M").price(BigDecimal.ZERO).stock(4).build();
        pc.addVariant(variant);
        product.addProductColor(pc);

        CartItem cartItem = CartItem.builder().variant(variant).quantity(2).build();
        cartItem.increaseQuantityCapped(5, variant.getStock());
        assertEquals(4, cartItem.getQuantity(), "CartItem must cap quantity at available stock");
        assertEquals(0, new BigDecimal("1800000").compareTo(cartItem.getLineTotal()),
                "CartItem should calculate its own discounted line total (4 * 450,000)");

        assertEquals(CustomerTier.MEMBER, CustomerTier.fromTotalSpent(new BigDecimal("1999999")));
        assertEquals(CustomerTier.GOLD, CustomerTier.fromTotalSpent(new BigDecimal("2000000")));
        assertEquals(CustomerTier.DIAMOND, CustomerTier.fromTotalSpent(new BigDecimal("5000000")));
        assertEquals("Kim cương", CustomerTier.DIAMOND.getDisplayName());
    }

    @Test
    void snapshotImmutabilityAllEntityConstructorsDomainInvariantsAndPaymentDipShouldHold() {
        // 1. Snapshot entities (OrderItem & StockImportItem) must not expose any public setters
        boolean orderItemHasPublicSetters = Arrays.stream(OrderItem.class.getDeclaredMethods())
                .anyMatch(m -> Modifier.isPublic(m.getModifiers()) && m.getName().startsWith("set"));
        assertFalse(orderItemHasPublicSetters, "OrderItem is an immutable snapshot and must not expose public setters");

        boolean stockImportItemHasPublicSetters = Arrays.stream(StockImportItem.class.getDeclaredMethods())
                .anyMatch(m -> Modifier.isPublic(m.getModifiers()) && m.getName().startsWith("set"));
        assertFalse(stockImportItemHasPublicSetters, "StockImportItem is an immutable snapshot and must not expose public setters");

        // 2. All 21 JPA @Entity classes must hide public constructors (PROTECTED no-arg for JPA + Builder)
        List<Class<?>> allEntities = List.of(
                Banner.class, Cart.class, CartItem.class, Category.class, Color.class,
                ContactMessage.class, Notification.class, Order.class, OrderItem.class,
                Product.class, ProductColor.class, ProductImage.class, ProductVariant.class,
                Review.class, Size.class, StockImport.class, StockImportItem.class,
                User.class, UserAddress.class, Voucher.class, Wishlist.class
        );
        for (Class<?> entityClass : allEntities) {
            boolean hasPublicConstructor = Arrays.stream(entityClass.getDeclaredConstructors())
                    .anyMatch(c -> Modifier.isPublic(c.getModifiers()));
            assertFalse(hasPublicConstructor,
                    entityClass.getSimpleName() + " must not expose public constructors");
        }

        // 3. Review, Voucher, and User must enforce domain invariants inside the entity
        assertThrows(BusinessException.class, () -> Review.builder().rating(0).comment("Sao không hợp lệ").build());
        assertThrows(BusinessException.class, () -> Review.builder().rating(6).comment("Sao vượt quá 5").build());

        LocalDateTime now = LocalDateTime.now();
        assertThrows(BusinessException.class, () -> Voucher.builder()
                .code("OVER100")
                .name("Giảm quá 100%")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("120"))
                .startDate(now)
                .endDate(now.plusDays(5))
                .build());
        assertThrows(BusinessException.class, () -> Voucher.builder()
                .code("BADDATE")
                .name("Ngày kết thúc trước ngày bắt đầu")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("50000"))
                .startDate(now.plusDays(5))
                .endDate(now)
                .build());

        assertThrows(BusinessException.class, () -> User.builder()
                .email("underage@luxe.vn")
                .passwordHash("hashed")
                .fullName("Chưa đủ 13 tuổi")
                .dateOfBirth(LocalDate.now().minusYears(5))
                .build());
        User normalizedUser = User.builder()
                .email("nam@luxe.vn")
                .passwordHash("hashed")
                .fullName("Nguyễn Văn Nam")
                .gender(com.fashionshop.be.domain.enums.Gender.fromString("nam"))
                .build();
        assertEquals(com.fashionshop.be.domain.enums.Gender.MALE, normalizedUser.getGender());

        // 4. VnPayPaymentStrategy must depend on an abstraction in pattern.payment (DIP), not concrete PaymentService
        boolean dependsOnConcreteService = Arrays.stream(VnPayPaymentStrategy.class.getDeclaredFields())
                .anyMatch(f -> f.getType().getName().startsWith("com.fashionshop.be.service."));
        assertFalse(dependsOnConcreteService,
                "VnPayPaymentStrategy must depend on a domain/pattern abstraction rather than a concrete service class");

        VnPayPaymentStrategy vnPayStrategy = new VnPayPaymentStrategy(
                (ord, ip) -> "https://sandbox.vnpayment.vn/pay?order=" + ord.getOrderCode() + "&ip=" + ip
        );
        Order vnpOrder = Order.builder()
                .orderCode("ORD-DIP-01")
                .recipientName("A")
                .recipientPhone("0901234567")
                .shippingAddress("HCM")
                .paymentMethod(PaymentMethod.VNPAY)
                .build();
        PaymentInitResult vnpInit = vnPayStrategy.initiatePayment(vnpOrder, "10.0.0.1");
        assertTrue(vnpInit.requiresRedirect());
        assertEquals("https://sandbox.vnpayment.vn/pay?order=ORD-DIP-01&ip=10.0.0.1", vnpInit.redirectUrl());
        assertEquals("VNPay", PaymentMethod.VNPAY.getDisplayName());
        assertTrue(PaymentMethod.VNPAY.isOnlinePrepaid());
        assertFalse(PaymentMethod.COD.isOnlinePrepaid());
    }

    @Test
    void productOrderEncapsulationAndInformationExpertExtensionsShouldHold() {
        // 1. Product invariants in @Builder and encapsulated pricing mutators (no raw setBasePrice / setDiscountPercent)
        assertThrows(BusinessException.class, () -> Product.builder()
                .name("Áo Giá Âm")
                .slug("ao-gia-am")
                .basePrice(new BigDecimal("-50000"))
                .build());
        assertThrows(BusinessException.class, () -> Product.builder()
                .name("Áo Giảm Âm")
                .slug("ao-giam-am")
                .basePrice(new BigDecimal("500000"))
                .discountPercent(-5)
                .build());
        assertThrows(BusinessException.class, () -> Product.builder()
                .name("Áo Giảm Quá 100")
                .slug("ao-giam-qua-100")
                .basePrice(new BigDecimal("500000"))
                .discountPercent(120)
                .build());

        boolean productHasLeakyPricingSetters = Arrays.stream(Product.class.getDeclaredMethods())
                .anyMatch(m -> Modifier.isPublic(m.getModifiers())
                        && (m.getName().equals("setBasePrice") || m.getName().equals("setDiscountPercent")));
        assertFalse(productHasLeakyPricingSetters,
                "Product must hide setBasePrice and setDiscountPercent behind validated domain methods");

        Product product = Product.builder()
                .name("Đầm Lụa Tuyết")
                .slug("dam-lua-tuyet")
                .basePrice(new BigDecimal("1000000"))
                .discountPercent(10)
                .build();
        assertThrows(BusinessException.class, () -> product.updateBasePrice(new BigDecimal("-1")));
        assertThrows(BusinessException.class, () -> product.updateDiscountPercent(-1));
        assertThrows(BusinessException.class, () -> product.updateDiscountPercent(101));

        product.updateBasePrice(new BigDecimal("1200000"));
        product.updateDiscountPercent(25);
        assertEquals(0, new BigDecimal("900000").compareTo(product.getEffectivePrice()));

        // 2. Order aggregate root must expose zero declared public set* methods
        boolean orderHasDeclaredPublicSetters = Arrays.stream(Order.class.getDeclaredMethods())
                .anyMatch(m -> Modifier.isPublic(m.getModifiers()) && m.getName().startsWith("set"));
        assertFalse(orderHasDeclaredPublicSetters,
                "Order aggregate root must not declare raw public setters");

        Order guestOrder = Order.builder()
                .orderCode("ORD-ENCAP-01")
                .recipientName("Khách Vãng Lai")
                .recipientPhone("0901112222")
                .shippingAddress("Quận 1, TP.HCM")
                .paymentMethod(PaymentMethod.COD)
                .build();
        assertThrows(BusinessException.class, () -> guestOrder.applyVoucherCode("   "));
        guestOrder.applyVoucherCode("  LUXE10  ");
        assertEquals("LUXE10", guestOrder.getVoucherCode());

        User memberA = User.builder().email("a@luxe.vn").passwordHash("h").fullName("Member A").build();
        User memberB = User.builder().email("b@luxe.vn").passwordHash("h").fullName("Member B").build();
        guestOrder.attachCustomerIfAbsent(memberA);
        guestOrder.attachCustomerIfAbsent(memberB);
        assertSame(memberA, guestOrder.getUser(), "attachCustomerIfAbsent must not overwrite an existing order owner");

        // 3. OrderItem GRASP Information Expert: getTotalCost()
        OrderItem itemWithCost = OrderItem.builder()
                .productName("Áo Vest")
                .colorName("Đen")
                .sizeName("L")
                .sku("VEST-DEN-L")
                .quantity(3)
                .unitPrice(new BigDecimal("1500000"))
                .costPrice(new BigDecimal("650000"))
                .build();
        assertEquals(0, new BigDecimal("1950000").compareTo(itemWithCost.getTotalCost()));

        // 4. PaymentStatus polymorphic domain policy label formatting
        assertEquals("Chưa thanh toán (COD)", PaymentStatus.UNPAID.formatLabel(PaymentMethod.COD));
        assertEquals("Chưa thanh toán (COD)", PaymentStatus.UNPAID.formatLabel(null));
        assertEquals("Đã thanh toán (VNPay)", PaymentStatus.PAID.formatLabel(PaymentMethod.VNPAY));
        assertEquals("Đã hoàn tiền", PaymentStatus.REFUNDED.formatLabel(PaymentMethod.BANK_TRANSFER));
    }

    @Test
    void coreAggregatesAndBaseEntityMustExposeZeroPublicSettersAcrossHierarchy() {
        List<Class<?>> strictlyEncapsulatedClasses = List.of(
                BaseEntity.class,
                Category.class,
                Product.class,
                Review.class,
                Order.class,
                OrderItem.class,
                StockImport.class,
                StockImportItem.class,
                Voucher.class,
                ProductVariant.class,
                Cart.class,
                CartItem.class,
                User.class
        );

        for (Class<?> domainClass : strictlyEncapsulatedClasses) {
            boolean hasAnyPublicSetter = Arrays.stream(domainClass.getMethods())
                    .anyMatch(m -> m.getDeclaringClass() != Object.class && m.getName().startsWith("set"));
            assertFalse(hasAnyPublicSetter,
                    domainClass.getSimpleName() + " must not expose any declared or inherited public set* mutators");
        }

        boolean hasPublicBackdateMutator = Arrays.stream(BaseEntity.class.getMethods())
                .anyMatch(m -> m.getName().equals("backdateCreatedAt"));
        assertFalse(hasPublicBackdateMutator,
                "BaseEntity must not expose public backdateCreatedAt mutator that weakens createdAt audit immutability");

        boolean orderMapperDependsOnRepositories = Arrays.stream(com.fashionshop.be.mapper.OrderMapper.class.getDeclaredFields())
                .anyMatch(f -> f.getType().getName().startsWith("com.fashionshop.be.repository."));
        assertFalse(orderMapperDependsOnRepositories,
                "OrderMapper must be a pure transformation component without Repository dependencies");

        Product stoppedProduct = Product.builder()
                .name("Áo Ngừng Kinh Doanh")
                .slug("ao-ngung-kinh-doanh")
                .basePrice(new BigDecimal("600000"))
                .isActive(false)
                .build();
        ProductColor stoppedPc = ProductColor.builder().isActive(true).build();
        ProductVariant stoppedVariant = ProductVariant.builder().sku("STOP-S").price(BigDecimal.ZERO).stock(10).build();
        stoppedPc.addVariant(stoppedVariant);
        stoppedProduct.addProductColor(stoppedPc);

        BusinessException stoppedEx = assertThrows(BusinessException.class, () -> stoppedVariant.deductStock(2),
                "ProductVariant.deductStock must reject purchase when owning Product is inactive");
        assertEquals(com.fashionshop.be.exception.ErrorCode.PRODUCT_STOPPED_BUSINESS, stoppedEx.getErrorCode());
        assertEquals(10, stoppedVariant.getStock(), "Stock must remain untouched when stopped product purchase is rejected");

        // Discontinued ProductColor must also reject sale availability
        stoppedProduct.changePublishState(true);
        stoppedPc.deactivate();
        BusinessException stoppedColorEx = assertThrows(BusinessException.class, stoppedVariant::ensureAvailableForSale);
        assertEquals(com.fashionshop.be.exception.ErrorCode.PRODUCT_STOPPED_BUSINESS, stoppedColorEx.getErrorCode());
        stoppedPc.activate();
        stoppedVariant.ensureAvailableForSale();

        // Category cycle protection (direct self-parent and indirect ancestor cycle) & encapsulated updateDetails
        Category catRoot = Category.builder().name("Nữ").slug("nu").isActive(true).build();
        Category catChild = Category.builder().name("Đầm").slug("dam").isActive(true).build();
        Category catSub = Category.builder().name("Đầm lụa").slug("dam-lua").isActive(true).build();
        catRoot.addChild(catChild);
        catChild.addChild(catSub);
        assertThrows(BusinessException.class, () -> catRoot.assignParent(catRoot), "Category cannot be its own parent");
        BusinessException cycleEx = assertThrows(BusinessException.class, () -> catRoot.assignParent(catSub),
                "Category cannot assign a descendant as its parent");
        assertEquals(com.fashionshop.be.exception.ErrorCode.CATEGORY_CYCLE_DETECTED, cycleEx.getErrorCode());
        catSub.updateDetails("  Đầm Lụa Cao Cấp  ", "dam-lua-cao-cap", "Mô tả mới", false);
        assertEquals("Đầm Lụa Cao Cấp", catSub.getName());
        assertFalse(catSub.isActive());

        // Review.updateContent enforces rating invariant (1..5)
        Review editableReview = Review.builder().rating(5).comment("Tốt").build();
        assertThrows(BusinessException.class, () -> editableReview.updateContent(0, "Lỗi"));
        assertThrows(BusinessException.class, () -> editableReview.updateContent(6, "Lỗi"));
        editableReview.updateContent(4, "  Rất ưng ý  ");
        assertEquals(4, editableReview.getRating());
        assertEquals("Rất ưng ý", editableReview.getComment());

        // Product.validateReadyForSale() encapsulates all 4 publishing invariants
        Product draftProd = Product.builder().name("Nháp").slug("nhap").basePrice(BigDecimal.ZERO).isActive(false).build();
        draftProd.validateReadyForSale(); // Draft skips active sale checks

        Product pubProd = Product.builder().name("Áo Mới").slug("ao-moi").basePrice(new BigDecimal("500")).isActive(true).build();
        assertEquals(com.fashionshop.be.exception.ErrorCode.PRODUCT_PRICE_REQUIRED,
                assertThrows(BusinessException.class, pubProd::validateReadyForSale).getErrorCode());

        pubProd.updateBasePrice(new BigDecimal("500000"));
        assertEquals(com.fashionshop.be.exception.ErrorCode.PRODUCT_IMAGES_REQUIRED,
                assertThrows(BusinessException.class, pubProd::validateReadyForSale).getErrorCode());

        ProductColor draftColorWithImg = ProductColor.builder().isActive(false).build();
        draftColorWithImg.addImage(ProductImage.builder().imageUrl("/img/draft.jpg").displayOrder(0).build());
        pubProd.addProductColor(draftColorWithImg);
        assertEquals(com.fashionshop.be.exception.ErrorCode.PRODUCT_VARIANTS_REQUIRED,
                assertThrows(BusinessException.class, pubProd::validateReadyForSale).getErrorCode());

        ProductColor activeBlack = ProductColor.builder().isActive(true).build();
        activeBlack.addImage(ProductImage.builder().imageUrl("/img/black.jpg").displayOrder(0).build());
        activeBlack.addVariant(ProductVariant.builder().sku("AM-BLK-S").price(new BigDecimal("500000")).stock(5).build());
        ProductColor activeWhiteMissingImg = ProductColor.builder().isActive(true).build();
        activeWhiteMissingImg.addVariant(ProductVariant.builder().sku("AM-WHT-S").price(new BigDecimal("500000")).stock(5).build());
        pubProd.addProductColor(activeBlack);
        pubProd.addProductColor(activeWhiteMissingImg);
        assertEquals(com.fashionshop.be.exception.ErrorCode.PRODUCT_COLOR_IMAGES_REQUIRED,
                assertThrows(BusinessException.class, pubProd::validateReadyForSale).getErrorCode());

        activeWhiteMissingImg.addImage(ProductImage.builder().imageUrl("/img/white.jpg").displayOrder(0).build());
        pubProd.validateReadyForSale(); // Now valid for sale!

        // Pure OrderMapper works without database or mocks
        com.fashionshop.be.mapper.OrderMapper pureMapper = new com.fashionshop.be.mapper.OrderMapper();
        Order mappedOrder = Order.builder()
                .orderCode("ORD-MAP-01")
                .recipientName("Khách LUXE")
                .recipientPhone("0901234567")
                .shippingAddress("Quận 1")
                .paymentMethod(PaymentMethod.COD)
                .build();
        mappedOrder.addItem(OrderItem.builder()
                .productId(101L)
                .productSlug("ao-blazer")
                .productName("Áo Blazer")
                .colorName("Đen")
                .sizeName("M")
                .sku("BLZ-M")
                .quantity(1)
                .unitPrice(new BigDecimal("900000"))
                .build());
        mappedOrder.addItem(OrderItem.builder()
                .productId(102L)
                .productSlug("quan-au")
                .productName("Quần Âu")
                .colorName("Đen")
                .sizeName("M")
                .sku("QA-M")
                .quantity(1)
                .unitPrice(new BigDecimal("700000"))
                .build());
        var orderDto = pureMapper.toOrderDto(mappedOrder, Set.of(101L));
        assertTrue(orderDto.getItems().get(0).isReviewed());
        assertFalse(orderDto.getItems().get(1).isReviewed());

        // Cart GRASP Information Expert: computes totalItems and totalPrice across CartItems
        Product blazer = Product.builder()
                .name("Áo Blazer Nữ")
                .slug("ao-blazer-nu")
                .basePrice(new BigDecimal("1000000"))
                .discountPercent(10)
                .build();
        ProductColor pc = ProductColor.builder().isActive(true).build();
        ProductVariant vS = ProductVariant.builder().sku("BLZ-S").price(BigDecimal.ZERO).stock(10).build();
        ProductVariant vM = ProductVariant.builder().sku("BLZ-M").price(new BigDecimal("1200000")).stock(10).build();
        pc.addVariant(vS);
        pc.addVariant(vM);
        blazer.addProductColor(pc);

        assertThrows(BusinessException.class, () -> vS.updateSellingPrice(new BigDecimal("-500")));
        vS.updateSellingPrice(new BigDecimal("1000000"));

        User cartOwner = User.builder().email("cart@luxe.vn").passwordHash("hash").fullName("Khách LUXE").build();
        assertTrue(cartOwner.fillPhoneIfAbsent("0911222333"));
        assertFalse(cartOwner.fillPhoneIfAbsent("0999888777"));
        assertEquals("0911222333", cartOwner.getPhone());
        assertThrows(BusinessException.class, () -> cartOwner.changePasswordHash("   "));

        Cart cart = Cart.builder().user(cartOwner).build();
        cart.addItem(CartItem.builder().variant(vS).quantity(2).build()); // 2 * 900,000 = 1,800,000
        cart.addItem(CartItem.builder().variant(vM).quantity(1).build()); // 1 * 1,080,000 = 1,080,000
        assertEquals(3, cart.getTotalItems());
        assertEquals(0, new BigDecimal("2880000").compareTo(cart.getTotalPrice()));

        // GRASP Creator & Information Expert on Voucher.createCampaign and StockImport.createReceipt
        LocalDateTime now = LocalDateTime.now();
        Voucher scheduledCampaign = Voucher.createCampaign(
                "  tet2027  ",
                null,
                DiscountType.FIXED_AMOUNT,
                new BigDecimal("100000"),
                new BigDecimal("500000"),
                null,
                now.plusDays(3),
                now.plusDays(15),
                50,
                now
        );
        assertEquals("TET2027", scheduledCampaign.getCode());
        assertEquals("Voucher TET2027", scheduledCampaign.getName());
        assertEquals(VoucherStatus.SCHEDULED, scheduledCampaign.getStatus());
        assertThrows(BusinessException.class, () -> Voucher.createCampaign(
                "TOO-SMALL",
                "Giảm dưới 1000đ",
                DiscountType.FIXED_AMOUNT,
                new BigDecimal("500"),
                BigDecimal.ZERO,
                null,
                now,
                now.plusDays(5),
                10,
                now
        ));

        StockImport receipt = StockImport.createReceipt("  Xưởng May Đông Á  ", "Nhập đợt 2", null);
        assertTrue(receipt.getImportCode().startsWith("NK-"));
        assertEquals("Xưởng May Đông Á", receipt.getSupplierName());
        assertEquals("admin@luxe.vn", receipt.getCreatedByEmail());

        // OrderNotificationTemplates (decoupled from OrderStatus domain enum)
        assertEquals("Đơn hàng đã giao thành công", OrderNotificationTemplates.title(OrderStatus.COMPLETED, "ORD-99"));
        assertTrue(OrderNotificationTemplates.message(OrderStatus.COMPLETED, "ORD-99").contains("ORD-99"));
    }

    @Test
    void allTwentyOneEntitiesMustExposeZeroPublicSettersAndEncapsulateRemainingDomainPolicies() {
        List<Class<?>> allDomainEntities = List.of(
                BaseEntity.class,
                Banner.class,
                Cart.class,
                CartItem.class,
                Category.class,
                Color.class,
                ContactMessage.class,
                Notification.class,
                Order.class,
                OrderItem.class,
                Product.class,
                ProductColor.class,
                ProductImage.class,
                ProductVariant.class,
                Review.class,
                Size.class,
                StockImport.class,
                StockImportItem.class,
                User.class,
                UserAddress.class,
                Voucher.class,
                Wishlist.class
        );

        for (Class<?> entityClass : allDomainEntities) {
            boolean hasAnyPublicSetter = Arrays.stream(entityClass.getMethods())
                    .anyMatch(m -> m.getDeclaringClass() != Object.class && m.getName().startsWith("set"));
            assertFalse(hasAnyPublicSetter,
                    entityClass.getSimpleName() + " must not expose any declared or inherited public set* mutators");
        }

        // 1. Color & Size encapsulated invariants and domain updates
        assertThrows(BusinessException.class, () -> Color.builder().name("   ").build());
        Color color = Color.builder().name("  Đỏ Đô  ").hexCode("  ").build();
        assertEquals("Đỏ Đô", color.getName());
        assertEquals("#221f20", color.getHexCode());
        color.updateDetails("Đỏ Ruby", "#A61C1C");
        assertEquals("Đỏ Ruby", color.getName());
        assertEquals("#A61C1C", color.getHexCode());
        color.rename("  Đỏ Nhung ");
        assertEquals("Đỏ Nhung", color.getName());
        color.updateHexCode("#880000");
        assertEquals("#880000", color.getHexCode());

        assertThrows(BusinessException.class, () -> Size.builder().name(" ").build());
        Size size = Size.builder().name(" xl ").sortOrder(4).build();
        assertEquals("XL", size.getName());
        size.updateDetails(" xxl ", 6);
        assertEquals("XXL", size.getName());
        assertEquals(6, size.getSortOrder());

        // 2. Banner & ProductImage encapsulated updates and invariants
        assertThrows(BusinessException.class, () -> Banner.builder().title(" ").imageUrl("/img.jpg").position(BannerPosition.HERO).build());
        assertThrows(BusinessException.class, () -> Banner.builder().title("Thu Đông").imageUrl(" ").position(BannerPosition.HERO).build());
        Banner banner = Banner.builder()
                .title("  BST Thu Đông  ")
                .imageUrl(" /banner.jpg ")
                .position(BannerPosition.HERO)
                .build();
        assertEquals("BST Thu Đông", banner.getTitle());
        assertTrue(banner.isActive());
        banner.toggleActive();
        assertFalse(banner.isActive());
        banner.updateDetails("BST Xuân Hè", "Thanh lịch", "/spring.jpg", "/danh-muc/nu", BannerPosition.FEATURED, 2, true);
        assertEquals("BST Xuân Hè", banner.getTitle());
        assertEquals(BannerPosition.FEATURED, banner.getPosition());
        assertEquals(2, banner.getSortOrder());
        assertTrue(banner.isActive());

        assertThrows(BusinessException.class, () -> ProductImage.builder().imageUrl("  ").build());
        assertThrows(BusinessException.class, () -> ProductImage.builder().imageUrl("/ok.jpg").displayOrder(-1).build());

        // 3. User & UserAddress single-default address book invariant + full address composition
        assertThrows(BusinessException.class, () -> UserAddress.composeFullAddress(" ", null, null, null, null));
        String composedAddr = UserAddress.composeFullAddress("68 Nguyễn Huệ", "Phường Bến Nghé", "Quận 1", "TP.HCM", null);
        assertEquals("68 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP.HCM", composedAddr);

        User customer = User.builder().email("addr@luxe.vn").passwordHash("h").fullName("Minh Anh").build();
        ReflectionTestUtils.setField(customer, "id", 10L);
        UserAddress addr1 = UserAddress.builder()
                .recipientName("Minh Anh")
                .phone("0901234567")
                .fullAddress(composedAddr)
                .isDefault(false)
                .build();
        ReflectionTestUtils.setField(addr1, "id", 1L);
        customer.addAddress(addr1);
        assertTrue(addr1.isDefault(), "First address added to User must automatically become default");

        UserAddress addr2 = UserAddress.builder()
                .recipientName("Minh Anh Văn Phòng")
                .phone("0909998888")
                .fullAddress("25 Tràng Tiền, Hà Nội")
                .isDefault(true)
                .build();
        ReflectionTestUtils.setField(addr2, "id", 2L);
        customer.addAddress(addr2);
        assertFalse(addr1.isDefault(), "Previous default address must be unmarked when a new default address is added");
        assertTrue(addr2.isDefault());

        addr1.updateDetails("Minh Anh Nhà Riêng", "0901112222", "TP.HCM", "Quận 3", "Phường 6", "12 Võ Văn Tần",
                "12 Võ Văn Tần, Phường 6, Quận 3, TP.HCM");
        assertEquals("Minh Anh Nhà Riêng", addr1.getRecipientName());

        customer.removeAddress(addr2);
        assertTrue(addr1.isDefault(), "Removing the default address must promote remaining address to default");

        // 4. Order Creator code generation, customer cancellation, unpaid cancellation & tracking verification
        String generatedOrderCode = Order.generateOrderCode(LocalDateTime.of(2026, 11, 28, 14, 30));
        assertTrue(generatedOrderCode.startsWith("ORD-261128-"));
        assertTrue(generatedOrderCode.matches("ORD-\\d{6}-[A-Z0-9]{8}"));

        User stranger = User.builder().email("other@luxe.vn").passwordHash("h").fullName("Người Lạ").build();
        ReflectionTestUtils.setField(stranger, "id", 99L);

        Order pendingOrder = Order.builder()
                .orderCode(generatedOrderCode)
                .user(customer)
                .recipientName("Minh Anh")
                .recipientPhone("0901234567")
                .shippingAddress(composedAddr)
                .paymentMethod(PaymentMethod.VNPAY)
                .build();

        assertEquals(ErrorCode.ORDER_PHONE_EMPTY,
                assertThrows(BusinessException.class, () -> pendingOrder.verifyTrackingPhone("  ")).getErrorCode());
        assertEquals(ErrorCode.ORDER_PHONE_MISMATCH,
                assertThrows(BusinessException.class, () -> pendingOrder.verifyTrackingPhone("0999999999")).getErrorCode());
        pendingOrder.verifyTrackingPhone(" 0901234567 ");

        assertThrows(ForbiddenException.class, () -> pendingOrder.cancelByCustomer(stranger, "Hủy hộ"));
        pendingOrder.cancelByCustomer(customer, "  Đổi mẫu khác  ");
        assertEquals(OrderStatus.CANCELLED, pendingOrder.getStatus());
        assertEquals("Đổi mẫu khác", pendingOrder.getCancelReason());

        Order paidPendingOrder = Order.builder()
                .orderCode("ORD-PAID-01")
                .user(customer)
                .recipientName("Khách VNPay")
                .recipientPhone("0901234567")
                .shippingAddress(composedAddr)
                .paymentMethod(PaymentMethod.VNPAY)
                .paymentStatus(PaymentStatus.PAID)
                .status(OrderStatus.PENDING)
                .build();
        assertEquals(ErrorCode.CANNOT_CANCEL_ORDER,
                assertThrows(BusinessException.class, () -> paidPendingOrder.cancelUnpaidCheckout(customer, null)).getErrorCode());

        // 5. ProductVariant default cost estimation policy (55% rounded HALF_UP)
        assertEquals(0, new BigDecimal("550000").compareTo(ProductVariant.estimateDefaultCostPrice(new BigDecimal("1000000"))));
    }

    @Test
    void facadePureMappersAggregateRootsAndScheduledVouchersMustAlignWithUmlDesign() {
        // 1. AdminController must coordinate Voucher/Customer/Review through AdminManagementService Facade
        boolean adminControllerUsesFacade = Arrays.stream(com.fashionshop.be.controller.AdminController.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.AdminManagementService.class);
        assertTrue(adminControllerUsesFacade,
                "AdminController must use AdminManagementService Facade as documented in UML report");

        boolean adminControllerBypassesFacade = Arrays.stream(com.fashionshop.be.controller.AdminController.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.AdminVoucherService.class
                        || f.getType() == com.fashionshop.be.service.AdminCustomerService.class
                        || f.getType() == com.fashionshop.be.service.ReviewService.class);
        assertFalse(adminControllerBypassesFacade,
                "AdminController must not bypass AdminManagementService Facade");

        // 2. CatalogMapper, UserMapper & StockImportMapper must be pure transformation components (SRP) with zero Repository fields
        List<Class<?>> pureMappers = List.of(
                com.fashionshop.be.mapper.CatalogMapper.class,
                com.fashionshop.be.mapper.OrderMapper.class,
                com.fashionshop.be.mapper.UserMapper.class,
                com.fashionshop.be.mapper.StockImportMapper.class
        );
        for (Class<?> mapperClass : pureMappers) {
            boolean mapperHasRepositories = Arrays.stream(mapperClass.getDeclaredFields())
                    .anyMatch(f -> f.getType().getName().startsWith("com.fashionshop.be.repository."));
            assertFalse(mapperHasRepositories,
                    mapperClass.getSimpleName() + " must be a pure DTO mapper without Repository dependencies");
        }

        // 3. Cart Aggregate Root: Neither CartService nor AdminProductService may bypass Cart via CartItemRepository
        List<Class<?>> cartTouchingServices = List.of(
                com.fashionshop.be.service.CartService.class,
                com.fashionshop.be.service.AdminProductService.class
        );
        for (Class<?> svcClass : cartTouchingServices) {
            boolean usesCartItemRepo = Arrays.stream(svcClass.getDeclaredFields())
                    .anyMatch(f -> f.getType().getName().endsWith("CartItemRepository"));
            assertFalse(usesCartItemRepo,
                    svcClass.getSimpleName() + " must operate through Cart Aggregate Root / Domain Event instead of CartItemRepository");
        }

        // 4. AccountService must operate on User Aggregate Root without UserAddressRepository bypass
        boolean accountServiceUsesAddressRepo = Arrays.stream(com.fashionshop.be.service.AccountService.class.getDeclaredFields())
                .anyMatch(f -> f.getType().getName().endsWith("UserAddressRepository"));
        assertFalse(accountServiceUsesAddressRepo,
                "AccountService must manage addresses through User Aggregate Root");

        // 5. Cart Aggregate Root rich behaviors (addOrIncreaseVariant, updateItemQuantity, removeItemById)
        Product dress = Product.builder()
                .name("Đầm Lụa")
                .slug("dam-lua")
                .basePrice(new BigDecimal("1000000"))
                .isActive(true)
                .build();
        ProductColor pc = ProductColor.builder().color(Color.builder().name("Đen").hexCode("#000").build()).isActive(true).build();
        ProductVariant variant = ProductVariant.builder()
                .size(Size.builder().name("S").sortOrder(1).build())
                .sku("DL-DEN-S")
                .price(new BigDecimal("1000000"))
                .stock(5)
                .build();
        ReflectionTestUtils.setField(variant, "id", 501L);
        pc.addVariant(variant);
        dress.addProductColor(pc);

        User buyer = User.builder().email("buyer@luxe.vn").passwordHash("h").fullName("Buyer").build();
        Cart cart = Cart.builder().user(buyer).build();
        cart.addOrIncreaseVariant(variant, 2);
        cart.addOrIncreaseVariant(variant, 10); // capped at stock = 5
        assertEquals(1, cart.getItems().size());
        assertEquals(5, cart.getTotalItems());

        CartItem firstItem = cart.getItems().get(0);
        ReflectionTestUtils.setField(firstItem, "id", 901L);
        cart.updateItemQuantity(901L, 3);
        assertEquals(3, cart.getTotalItems());

        ProductVariant secondVariant = ProductVariant.builder()
                .size(Size.builder().name("M").sortOrder(2).build())
                .sku("DL-DEN-M")
                .price(new BigDecimal("1000000"))
                .stock(5)
                .build();
        ReflectionTestUtils.setField(secondVariant, "id", 502L);
        pc.addVariant(secondVariant);
        cart.addOrIncreaseVariant(secondVariant, 1);
        assertEquals(2, cart.getItems().size());
        assertTrue(cart.removeItemsByVariantId(502L), "removeItemsByVariantId must purge matching variant from Cart");
        assertEquals(1, cart.getItems().size());
        assertEquals(501L, cart.getItems().get(0).getVariant().getId());

        cart.updateItemQuantity(901L, 0); // <= 0 removes item from aggregate
        assertTrue(cart.getItems().isEmpty());

        // 6. Scheduled Voucher auto-activation when startDate arrives
        LocalDateTime createdTime = LocalDateTime.now();
        Voucher scheduled = Voucher.createCampaign(
                "FLASH50",
                "Flash Sale Hẹn Giờ",
                DiscountType.FIXED_AMOUNT,
                new BigDecimal("50000"),
                new BigDecimal("200000"),
                null,
                createdTime.plusHours(2),
                createdTime.plusDays(2),
                10,
                createdTime
        );
        assertEquals(VoucherStatus.SCHEDULED, scheduled.getStatus());
        assertFalse(scheduled.isUsableAt(createdTime));
        assertEquals(VoucherPhase.UPCOMING, scheduled.resolvePhase(createdTime));

        LocalDateTime activeTime = createdTime.plusHours(3);
        assertTrue(scheduled.isUsableAt(activeTime),
                "Scheduled voucher must automatically become usable once startDate is reached");
        scheduled.validateApplicable(new BigDecimal("500000"), activeTime);
        assertEquals(VoucherPhase.RUNNING, scheduled.resolvePhase(activeTime));
        scheduled.consumeUsage();
        assertEquals(VoucherStatus.ACTIVE, scheduled.getStatus());
    }

    @Test
    void orderPaymentGuardsStockRestoreOnCancelAndDiscountTypeTermsMustHold() {
        User owner = User.builder().email("owner@luxe.vn").passwordHash("h").fullName("Owner").build();
        ReflectionTestUtils.setField(owner, "id", 10L);
        User stranger = User.builder().email("stranger@luxe.vn").passwordHash("h").fullName("Stranger").build();
        ReflectionTestUtils.setField(stranger, "id", 20L);

        Order userOrder = Order.builder()
                .orderCode("ORD-261128-AB12CD34")
                .user(owner)
                .recipientName("Owner")
                .recipientPhone("0901234567")
                .shippingAddress("1 Lê Lợi, TP.HCM")
                .paymentMethod(PaymentMethod.VNPAY)
                .build();

        userOrder.ensurePayableBy(owner, null);
        assertThrows(ForbiddenException.class, () -> userOrder.ensurePayableBy(stranger, "0901234567"));
        assertThrows(ForbiddenException.class, () -> userOrder.ensurePayableBy(null, "0901234567"));
        assertThrows(ForbiddenException.class, () -> userOrder.cancelUnpaidCheckout(stranger, "Hủy hộ"));

        Order guestOrder = Order.builder()
                .orderCode("ORD-261128-EF56GH78")
                .recipientName("Guest")
                .recipientPhone("0912345678")
                .shippingAddress("2 Hai Bà Trưng, Hà Nội")
                .paymentMethod(PaymentMethod.VNPAY)
                .build();

        guestOrder.ensurePayableBy(null, "0912345678");
        assertEquals(ErrorCode.ORDER_PHONE_MISMATCH,
                assertThrows(BusinessException.class, () -> guestOrder.ensurePayableBy(null, "0999999999")).getErrorCode());

        // confirmOnlinePayment guards, paid-amount invariant & idempotency
        Order pricedVnpOrder = Order.builder()
                .orderCode("ORD-261128-AMT00001")
                .recipientName("VNPay Buyer")
                .recipientPhone("0912345678")
                .shippingAddress("2 Hai Bà Trưng, Hà Nội")
                .paymentMethod(PaymentMethod.VNPAY)
                .totalAmount(new BigDecimal("650000.00"))
                .build();
        assertEquals(ErrorCode.PAYMENT_AMOUNT_MISMATCH,
                assertThrows(BusinessException.class, () -> pricedVnpOrder.confirmOnlinePayment(null)).getErrorCode());
        assertEquals(ErrorCode.PAYMENT_AMOUNT_MISMATCH,
                assertThrows(BusinessException.class,
                        () -> pricedVnpOrder.confirmOnlinePayment(new BigDecimal("640000"))).getErrorCode());
        assertEquals(PaymentStatus.UNPAID, pricedVnpOrder.getPaymentStatus());
        assertEquals(OrderStatus.PENDING, pricedVnpOrder.getStatus());

        pricedVnpOrder.confirmOnlinePayment(new BigDecimal("650000"));
        assertEquals(PaymentStatus.PAID, pricedVnpOrder.getPaymentStatus());
        assertEquals(OrderStatus.PROCESSING, pricedVnpOrder.getStatus());

        Order codOrder = Order.builder()
                .orderCode("ORD-261128-COD00001")
                .recipientName("COD User")
                .recipientPhone("0901112222")
                .shippingAddress("3 Trần Phú, Đà Nẵng")
                .paymentMethod(PaymentMethod.COD)
                .build();
        assertEquals(ErrorCode.PAYMENT_INVALID,
                assertThrows(BusinessException.class, codOrder::confirmOnlinePayment).getErrorCode());

        guestOrder.confirmOnlinePayment();
        assertEquals(PaymentStatus.PAID, guestOrder.getPaymentStatus());
        assertEquals(OrderStatus.PROCESSING, guestOrder.getStatus());
        guestOrder.confirmOnlinePayment(); // idempotent second call
        assertEquals(PaymentStatus.PAID, guestOrder.getPaymentStatus());
        assertEquals(OrderStatus.PROCESSING, guestOrder.getStatus());

        Order cancelledVnpayOrder = Order.builder()
                .orderCode("ORD-261128-CAN00001")
                .recipientName("Cancelled User")
                .recipientPhone("0903334444")
                .shippingAddress("4 Nguyễn Trãi, Hà Nội")
                .paymentMethod(PaymentMethod.VNPAY)
                .status(OrderStatus.CANCELLED)
                .build();
        assertEquals(ErrorCode.ORDER_STATUS_INVALID,
                assertThrows(BusinessException.class, cancelledVnpayOrder::confirmOnlinePayment).getErrorCode());

        // Domain-owned stock restoration upon Order cancellation
        ProductVariant variant = ProductVariant.builder()
                .sku("SKU-CANCEL-01")
                .price(new BigDecimal("500000"))
                .stock(3) // 5 initially, 2 deducted for order
                .build();
        Order stockOrder = Order.builder()
                .orderCode("ORD-261128-STK00001")
                .recipientName("Stock Buyer")
                .recipientPhone("0905556666")
                .shippingAddress("5 Cầu Giấy, Hà Nội")
                .paymentMethod(PaymentMethod.COD)
                .build();
        stockOrder.addItem(OrderItem.builder()
                .variant(variant)
                .productName("Áo Sơ Mi Lụa")
                .colorName("Trắng")
                .sizeName("M")
                .sku("SKU-CANCEL-01")
                .quantity(2)
                .unitPrice(new BigDecimal("500000"))
                .build());
        stockOrder.transitionTo(OrderStatus.CANCELLED, "Khách đổi ý");
        assertEquals(5, variant.getStock());

        // Polymorphic DiscountType.validateTerms() (OCP)
        DiscountType.PERCENTAGE.validateTerms(new BigDecimal("20"), new BigDecimal("100000"));
        DiscountType.FIXED_AMOUNT.validateTerms(new BigDecimal("50000"), null);
        assertEquals(ErrorCode.VOUCHER_DISCOUNT_INVALID,
                assertThrows(BusinessException.class,
                        () -> DiscountType.PERCENTAGE.validateTerms(new BigDecimal("150"), null)).getErrorCode());
        assertEquals(ErrorCode.VOUCHER_DISCOUNT_INVALID,
                assertThrows(BusinessException.class,
                        () -> DiscountType.FIXED_AMOUNT.validateTerms(new BigDecimal("500"), null)).getErrorCode());
    }

    @Test
    void servicesAndControllersMustRespectUserAggregateSrpDipAndTypedRequestBodies() {
        // 1. User Aggregate Root: No application service may bypass User by injecting UserAddressRepository directly
        List<Class<?>> userFacingServices = List.of(
                com.fashionshop.be.service.AuthService.class,
                com.fashionshop.be.service.AccountService.class,
                com.fashionshop.be.service.AdminCustomerService.class
        );
        for (Class<?> svcClass : userFacingServices) {
            boolean usesAddressRepoDirectly = Arrays.stream(svcClass.getDeclaredFields())
                    .anyMatch(f -> f.getType().getSimpleName().equals("UserAddressRepository"));
            assertFalse(usesAddressRepoDirectly,
                    svcClass.getSimpleName() + " must manage/read addresses via User Aggregate Root, not UserAddressRepository");
        }

        // 2. SRP & Bounded Context Cohesion: Storefront CatalogService must not depend on AdminProductService,
        // and AdminController must coordinate via AdminManagementService rather than Storefront CatalogService
        boolean catalogServiceDependsOnAdminProduct = Arrays.stream(com.fashionshop.be.service.CatalogService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.AdminProductService.class);
        assertFalse(catalogServiceDependsOnAdminProduct,
                "Storefront CatalogService must not depend on AdminProductService");

        boolean adminControllerDependsOnStorefrontCatalog = Arrays.stream(com.fashionshop.be.controller.AdminController.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.CatalogService.class);
        assertFalse(adminControllerDependsOnStorefrontCatalog,
                "AdminController must use AdminManagementService Facade instead of Storefront CatalogService");

        // 3. AuthService SRP & DIP: must delegate in-memory OTP state and Google token decoding to dedicated abstractions
        boolean authServiceHasRawMapsOrObjectMapper = Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredFields())
                .anyMatch(f -> java.util.Map.class.isAssignableFrom(f.getType())
                        || f.getType().getSimpleName().equals("ObjectMapper"));
        assertFalse(authServiceHasRawMapsOrObjectMapper,
                "AuthService must delegate OTP storage and Google token parsing to dedicated DIP collaborators");

        boolean authServiceDependsOnOtpAndGoogleAbstractions = Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.security.OtpService.class)
                && Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.security.GoogleTokenVerifier.class);
        assertTrue(authServiceDependsOnOtpAndGoogleAbstractions,
                "AuthService must depend on OtpService and GoogleTokenVerifier interfaces (DIP)");

        // Verify InMemoryOtpService cooldown, purpose isolation, invalid code, and single-use consumption
        com.fashionshop.be.security.OtpService otpService = new com.fashionshop.be.security.InMemoryOtpService();
        String regCode = otpService.issueOtp(com.fashionshop.be.security.OtpPurpose.REGISTER, "  Test@Luxe.vn ");
        assertEquals(6, regCode.length());
        assertEquals(ErrorCode.OTP_COOLDOWN,
                assertThrows(BusinessException.class,
                        () -> otpService.issueOtp(com.fashionshop.be.security.OtpPurpose.REGISTER, "test@luxe.vn")).getErrorCode());
        // Different OtpPurpose must remain isolated from REGISTER cooldown/code
        String forgotCode = otpService.issueOtp(com.fashionshop.be.security.OtpPurpose.FORGOT_PASSWORD, "test@luxe.vn");
        assertNotNull(forgotCode);
        assertEquals(ErrorCode.OTP_INVALID,
                assertThrows(BusinessException.class,
                        () -> otpService.verifyAndConsumeOtp(com.fashionshop.be.security.OtpPurpose.REGISTER, "test@luxe.vn", "000000")
                ).getErrorCode());
        otpService.verifyAndConsumeOtp(com.fashionshop.be.security.OtpPurpose.REGISTER, "test@luxe.vn", regCode);
        assertEquals(ErrorCode.OTP_EXPIRED,
                assertThrows(BusinessException.class,
                        () -> otpService.verifyAndConsumeOtp(com.fashionshop.be.security.OtpPurpose.REGISTER, "test@luxe.vn", regCode)
                ).getErrorCode());

        // Verify GoogleJwtPayloadVerifier adapter decodes valid JWT payload and rejects malformed/missing-email tokens
        com.fashionshop.be.security.GoogleTokenVerifier verifier = new com.fashionshop.be.security.GoogleJwtPayloadVerifier();
        String validPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"email\":\"GoogleUser@Luxe.vn\",\"name\":\"  Lê Minh  \",\"picture\":\"https://img.luxe.vn/a.png\"}"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        com.fashionshop.be.security.GoogleUserProfile profile = verifier.verifyAndExtractProfile("hdr." + validPayload + ".sig");
        assertEquals("googleuser@luxe.vn", profile.email());
        assertEquals("Lê Minh", profile.fullName());
        assertEquals("https://img.luxe.vn/a.png", profile.avatarUrl());
        assertThrows(com.fashionshop.be.exception.UnauthorizedException.class, () -> verifier.verifyAndExtractProfile("invalid-token"));
        String missingEmailPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"name\":\"No Email\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(ErrorCode.GOOGLE_EMAIL_NOT_FOUND,
                assertThrows(com.fashionshop.be.exception.UnauthorizedException.class,
                        () -> verifier.verifyAndExtractProfile("hdr." + missingEmailPayload + ".sig")).getErrorCode());

        // 4. Encapsulation at Controller Boundary: Zero @RequestBody Map<...> parameters across all REST controllers
        List<Class<?>> allControllers = List.of(
                com.fashionshop.be.controller.AccountController.class,
                com.fashionshop.be.controller.AdminController.class,
                com.fashionshop.be.controller.AuthController.class,
                com.fashionshop.be.controller.BannerController.class,
                com.fashionshop.be.controller.CartController.class,
                com.fashionshop.be.controller.CatalogController.class,
                com.fashionshop.be.controller.ContactController.class,
                com.fashionshop.be.controller.HealthController.class,
                com.fashionshop.be.controller.NotificationController.class,
                com.fashionshop.be.controller.OrderController.class,
                com.fashionshop.be.controller.PaymentController.class
        );
        for (Class<?> controllerClass : allControllers) {
            for (java.lang.reflect.Method method : controllerClass.getDeclaredMethods()) {
                for (java.lang.reflect.Parameter param : method.getParameters()) {
                    if (param.isAnnotationPresent(org.springframework.web.bind.annotation.RequestBody.class)) {
                        assertFalse(java.util.Map.class.isAssignableFrom(param.getType()),
                                controllerClass.getSimpleName() + "." + method.getName()
                                        + " must use a typed Request DTO instead of raw @RequestBody Map");
                    }
                }
            }
        }
    }

    @Test
    void unifiedAdminFacadePolymorphicDiscountBenefitOrderTimestampExpertAndVnPayAdapterMustHold() {
        // 1. Unified GoF Facade: AdminController must depend exclusively on AdminManagementService
        java.lang.reflect.Field[] adminControllerFields = com.fashionshop.be.controller.AdminController.class.getDeclaredFields();
        assertEquals(1, adminControllerFields.length,
                "AdminController must depend solely on AdminManagementService Facade");
        assertEquals(com.fashionshop.be.service.AdminManagementService.class, adminControllerFields[0].getType());

        // 2. Polymorphic DiscountType.formatBenefit() (OCP & Information Expert)
        assertEquals("10% (Tối đa 150.000 ₫)",
                DiscountType.PERCENTAGE.formatBenefit(new BigDecimal("10.00"), new BigDecimal("150000")));
        assertEquals("15%",
                DiscountType.PERCENTAGE.formatBenefit(new BigDecimal("15"), null));
        assertEquals("50.000 ₫",
                DiscountType.FIXED_AMOUNT.formatBenefit(new BigDecimal("50000"), null));

        // 3. GRASP Information Expert on Order: effective milestone timestamps resolved inside Order
        LocalDateTime createdTime = LocalDateTime.of(2026, 11, 20, 9, 0);
        LocalDateTime updatedTime = LocalDateTime.of(2026, 11, 21, 15, 30);

        Order pendingOrder = Order.builder()
                .orderCode("ORD-TS-PENDING")
                .recipientName("A")
                .recipientPhone("0901234567")
                .shippingAddress("HCM")
                .status(OrderStatus.PENDING)
                .build();
        ReflectionTestUtils.setField(pendingOrder, "createdAt", createdTime);
        ReflectionTestUtils.setField(pendingOrder, "updatedAt", updatedTime);
        assertNull(pendingOrder.resolveConfirmedAt());
        assertNull(pendingOrder.resolveShippingAt());
        assertNull(pendingOrder.resolveCompletedAt());
        assertNull(pendingOrder.resolveCancelledAt());

        Order legacyCompletedOrder = Order.builder()
                .orderCode("ORD-TS-COMPLETED")
                .recipientName("B")
                .recipientPhone("0901234567")
                .shippingAddress("HN")
                .status(OrderStatus.COMPLETED)
                .build();
        ReflectionTestUtils.setField(legacyCompletedOrder, "createdAt", createdTime);
        ReflectionTestUtils.setField(legacyCompletedOrder, "updatedAt", updatedTime);
        assertEquals(createdTime, legacyCompletedOrder.resolveConfirmedAt());
        assertEquals(updatedTime, legacyCompletedOrder.resolveShippingAt());
        assertEquals(updatedTime, legacyCompletedOrder.resolveCompletedAt());
        assertNull(legacyCompletedOrder.resolveCancelledAt());

        // 4. Adapter Pattern & SRP: VnPayGatewayAdapter owns VNPay URL generation & HMAC verification, decoupled from PaymentService
        assertFalse(com.fashionshop.be.pattern.payment.VnPayUrlGenerator.class
                        .isAssignableFrom(com.fashionshop.be.service.PaymentService.class),
                "PaymentService must delegate gateway protocol details to VnPayGatewayAdapter instead of implementing VnPayUrlGenerator");

        com.fashionshop.be.config.VnPayConfig vnPayConfig = new com.fashionshop.be.config.VnPayConfig();
        ReflectionTestUtils.setField(vnPayConfig, "vnpPayUrl", "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
        ReflectionTestUtils.setField(vnPayConfig, "vnpReturnUrl", "http://localhost:3000/vnpay-return");
        ReflectionTestUtils.setField(vnPayConfig, "vnpTmnCode", "2RPFNCWG");
        ReflectionTestUtils.setField(vnPayConfig, "vnpHashSecret", "GQZPEBYVQBQQHDNXTLMGMNPNECJWJING");

        com.fashionshop.be.pattern.payment.VnPayGatewayAdapter adapter =
                new com.fashionshop.be.pattern.payment.VnPayGatewayAdapter(vnPayConfig);

        Order vnpOrder = Order.builder()
                .orderCode("ORD-VNP-ADAPTER-01")
                .recipientName("Khách VNPay")
                .recipientPhone("0901234567")
                .shippingAddress("Quận 1")
                .paymentMethod(PaymentMethod.VNPAY)
                .totalAmount(new BigDecimal("650000"))
                .build();
        String paymentUrl = adapter.createVnPayPaymentUrl(vnpOrder, "127.0.0.1");
        assertTrue(paymentUrl.startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?"));
        assertTrue(paymentUrl.contains("vnp_TxnRef=ORD-VNP-ADAPTER-01"));
        assertTrue(paymentUrl.contains("vnp_SecureHash="));

        assertEquals(ErrorCode.VNPAY_SIGNATURE_MISSING,
                assertThrows(BusinessException.class,
                        () -> adapter.verifyCallbackSignature(java.util.Map.of("vnp_TxnRef", "ORD-VNP-ADAPTER-01"))).getErrorCode());

        assertEquals(ErrorCode.VNPAY_SIGNATURE_INVALID,
                assertThrows(BusinessException.class,
                        () -> adapter.verifyCallbackSignature(java.util.Map.of(
                                "vnp_TxnRef", "ORD-VNP-ADAPTER-01",
                                "vnp_SecureHash", "deadbeef"
                        ))).getErrorCode());
    }

    @Test
    void storefrontDtosMustHideInternalCostPriceAndPaymentServiceMustDependOnPortInterface() {
        Category cat = Category.builder().name("Nữ").slug("nu").isActive(true).build();
        Product product = Product.builder()
                .category(cat)
                .name("Áo Khoác Dạ")
                .slug("ao-khoac-da")
                .skuPrefix("AKD-01")
                .basePrice(new BigDecimal("1800000"))
                .isActive(true)
                .build();
        ProductColor blackColor = ProductColor.builder()
                .color(Color.builder().name("Đen").hexCode("#111111").build())
                .isActive(true)
                .build();
        blackColor.addImage(ProductImage.builder().imageUrl("/img/akd-black.jpg").displayOrder(0).build());
        ProductVariant variantM = ProductVariant.builder()
                .size(Size.builder().name("M").sortOrder(2).build())
                .sku("AKD-01-DEN-M")
                .price(new BigDecimal("1800000"))
                .costPrice(new BigDecimal("950000"))
                .stock(6)
                .build();
        blackColor.addVariant(variantM);
        product.addProductColor(blackColor);

        com.fashionshop.be.mapper.CatalogMapper catalogMapper = new com.fashionshop.be.mapper.CatalogMapper();
        var publicProductDto = catalogMapper.toProductDto(product, false);
        assertNull(publicProductDto.getProductColors().get(0).getVariants().get(0).getCostPrice(),
                "Storefront VariantDto must hide internal ERP costPrice");
        assertTrue(publicProductDto.getAdminVariants().isEmpty(),
                "Storefront ProductResponseDto must not expose adminVariants");

        var adminProductDto = catalogMapper.toProductDto(product, true);
        assertEquals(0, new BigDecimal("950000").compareTo(
                adminProductDto.getProductColors().get(0).getVariants().get(0).getCostPrice()),
                "Admin VariantDto must retain costPrice for ERP management");
        assertEquals(1, adminProductDto.getAdminVariants().size());

        Order order = Order.builder()
                .orderCode("ORD-HIDE-COST-01")
                .recipientName("Khách Hàng")
                .recipientPhone("0901234567")
                .shippingAddress("Quận 1, TP.HCM")
                .paymentMethod(PaymentMethod.COD)
                .build();
        order.addItem(OrderItem.builder()
                .variant(variantM)
                .productId(1L)
                .productName("Áo Khoác Dạ")
                .colorName("Đen")
                .sizeName("M")
                .sku("AKD-01-DEN-M")
                .quantity(1)
                .unitPrice(new BigDecimal("1800000"))
                .costPrice(new BigDecimal("950000"))
                .build());

        com.fashionshop.be.mapper.OrderMapper orderMapper = new com.fashionshop.be.mapper.OrderMapper();
        var customerOrderDto = orderMapper.toOrderDto(order);
        assertNull(customerOrderDto.getItems().get(0).getCostPrice(),
                "Customer/Guest OrderItemDto must hide internal ERP costPrice");
        var adminOrderDto = orderMapper.toOrderDto(order, Set.of(), true);
        assertEquals(0, new BigDecimal("950000").compareTo(adminOrderDto.getItems().get(0).getCostPrice()),
                "Admin OrderItemDto must expose historical snapshot costPrice");

        // PaymentService must depend on VnPaySignatureVerifier interface port rather than concrete VnPayGatewayAdapter (DIP & ISP)
        boolean dependsOnConcreteVnPayAdapter = Arrays.stream(com.fashionshop.be.service.PaymentService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.pattern.payment.VnPayGatewayAdapter.class);
        assertFalse(dependsOnConcreteVnPayAdapter,
                "PaymentService must depend on VnPaySignatureVerifier abstraction instead of concrete VnPayGatewayAdapter");
        boolean dependsOnSignatureVerifierPort = Arrays.stream(com.fashionshop.be.service.PaymentService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.pattern.payment.VnPaySignatureVerifier.class);
        assertTrue(dependsOnSignatureVerifierPort,
                "PaymentService must inject VnPaySignatureVerifier DIP port");
        assertTrue(com.fashionshop.be.pattern.payment.VnPaySignatureVerifier.class
                .isAssignableFrom(com.fashionshop.be.pattern.payment.VnPayGatewayAdapter.class));

        // GRASP Information Expert on Product & ProductColor for variant/color/image lookup and deduplication
        assertSame(blackColor, product.findColorByName("  đen ").orElse(null));
        assertTrue(product.findColorByName("Trắng").isEmpty());

        ReflectionTestUtils.setField(variantM, "id", 77L);
        assertSame(variantM, blackColor.findVariantByIdOrSizeName(77L, "XL").orElse(null));
        assertSame(variantM, blackColor.findVariantByIdOrSizeName(null, "m").orElse(null));
        assertTrue(blackColor.findVariantByIdOrSizeName(999L, "XXL").isEmpty());

        blackColor.addUniqueImageUrl(" /img/akd-black.jpg "); // duplicate ignored
        blackColor.addUniqueImageUrl(" /img/akd-black-2.jpg ");
        assertEquals(2, blackColor.getImages().size());
        assertEquals("/img/akd-black-2.jpg", blackColor.getImages().get(1).getImageUrl());
        assertEquals(1, blackColor.getImages().get(1).getDisplayOrder());

        // Information Hiding on AuthResponse: HTTP boundary strips raw JWT while preserving user DTO
        com.fashionshop.be.dto.AuthDtos.UserDto userDto = com.fashionshop.be.dto.AuthDtos.UserDto.builder()
                .id("1")
                .email("cookie@luxe.vn")
                .name("Cookie User")
                .isAdmin(false)
                .build();
        com.fashionshop.be.dto.AuthDtos.AuthResponse internalAuth = com.fashionshop.be.dto.AuthDtos.AuthResponse.builder()
                .token("jwt-secret-token")
                .user(userDto)
                .build();
        com.fashionshop.be.dto.AuthDtos.AuthResponse publicAuth = internalAuth.withoutToken();
        assertEquals("jwt-secret-token", internalAuth.getToken());
        assertNull(publicAuth.getToken(), "HTTP AuthResponse must strip raw JWT token when stored in HttpOnly cookie");
        assertSame(userDto, publicAuth.getUser());
    }

    @Test
    void emailDipPortCompositionRepositoriesUserBehaviorsAndVoucherActionPolymorphismMustHold() {
        // 1. DIP & SRP on Email subsystem: AuthService & ContactService depend on EmailSender interface,
        // while HTML rendering lives in pure EmailTemplateBuilder separate from EmailService SMTP transport
        boolean authUsesConcreteEmailService = Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.EmailService.class);
        assertFalse(authUsesConcreteEmailService, "AuthService must depend on EmailSender abstraction instead of concrete EmailService");
        boolean authUsesEmailSenderPort = Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.EmailSender.class);
        assertTrue(authUsesEmailSenderPort, "AuthService must inject EmailSender DIP port");

        boolean contactUsesConcreteEmailService = Arrays.stream(com.fashionshop.be.service.ContactService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.EmailService.class);
        assertFalse(contactUsesConcreteEmailService, "ContactService must depend on EmailSender abstraction instead of concrete EmailService");
        boolean contactUsesEmailSenderPort = Arrays.stream(com.fashionshop.be.service.ContactService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == com.fashionshop.be.service.EmailSender.class);
        assertTrue(contactUsesEmailSenderPort, "ContactService must inject EmailSender DIP port");

        assertTrue(com.fashionshop.be.service.EmailSender.class.isInterface());
        assertTrue(com.fashionshop.be.service.EmailSender.class.isAssignableFrom(com.fashionshop.be.service.EmailService.class));

        com.fashionshop.be.service.EmailTemplateBuilder templateBuilder = new com.fashionshop.be.service.EmailTemplateBuilder();
        String otpHtml = templateBuilder.buildOtpHtml("user@luxe.vn", "123456", "Đăng Ký", "Xác thực tài khoản");
        assertTrue(otpHtml.contains("123456") && otpHtml.contains("user@luxe.vn"));

        ContactMessage contactMsg = ContactMessage.builder()
                .fullName("Nguyễn <script>An</script>")
                .email("an@luxe.vn")
                .subject("Hỏi đáp")
                .message("Tư vấn size")
                .build();
        contactMsg.reply("Mặc size M ạ");
        String confirmHtml = templateBuilder.buildContactConfirmationHtml(contactMsg);
        assertTrue(confirmHtml.contains("&lt;script&gt;An&lt;/script&gt;"));
        String replyHtml = templateBuilder.buildContactReplyHtml(contactMsg);
        assertTrue(replyHtml.contains("Mặc size M ạ"));

        // 2. UML Composition Encapsulation: Child entities (CartItem, UserAddress, ProductImage) must not expose standalone Repositories
        for (String removedRepo : List.of(
                "com.fashionshop.be.repository.CartItemRepository",
                "com.fashionshop.be.repository.UserAddressRepository",
                "com.fashionshop.be.repository.ProductImageRepository",
                "com.fashionshop.be.service.AddressUtils"
        )) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName(removedRepo),
                    removedRepo + " must not exist; Composition child entities and address parsing belong to their owning Domain classes");
        }

        // 3. Tell, Don't Ask on User (ensureActiveAccount + syncShippingAddressIfAbsent) & zero test backdoors on AuthService
        boolean authHasTestBackdoor = Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("getOtpForTesting"));
        assertFalse(authHasTestBackdoor, "AuthService must not expose test-only backdoor methods in production code");

        User activeUser = User.builder()
                .email("tell@luxe.vn")
                .passwordHash("hashed")
                .fullName("Minh Châu")
                .build();
        activeUser.ensureActiveAccount();
        activeUser.lockAccount();
        assertEquals(ErrorCode.ACCOUNT_LOCKED,
                assertThrows(ForbiddenException.class, activeUser::ensureActiveAccount).getErrorCode());
        activeUser.unlockAccount();
        activeUser.ensureActiveAccount();

        UserAddress.ParsedAddress parsed = UserAddress.parseRawAddress("68 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP.HCM");
        assertEquals("TP.HCM", parsed.province());
        assertEquals("Quận 1", parsed.district());
        assertEquals("Phường Bến Nghé", parsed.ward());
        assertEquals("68 Nguyễn Huệ", parsed.streetAddress());

        assertTrue(activeUser.syncShippingAddressIfAbsent("Minh Châu", "0912345678", "68 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP.HCM"));
        assertEquals(1, activeUser.getAddresses().size());
        assertTrue(activeUser.getAddresses().get(0).isDefault());
        assertEquals("0912345678", activeUser.getPhone());
        assertFalse(activeUser.syncShippingAddressIfAbsent("Minh Châu", "0912345678", "68 nguyen hue - phuong ben nghe, quan 1, tp hcm"),
                "Duplicate shipping address after accent/punctuation normalization must not be added twice");

        // 4. Polymorphic VoucherAction enum replaces switch-case branching in AdminVoucherService
        LocalDateTime now = LocalDateTime.now();
        Voucher campaign = Voucher.createCampaign(
                "POLY50", "Khuyến mãi đa hình", DiscountType.FIXED_AMOUNT,
                new BigDecimal("50000"), BigDecimal.ZERO, null,
                now.plusDays(2), now.plusDays(10), 20, now
        );
        assertEquals(VoucherStatus.SCHEDULED, campaign.getStatus());
        com.fashionshop.be.domain.enums.VoucherAction.fromString(" start_now ").applyTo(campaign);
        assertEquals(VoucherStatus.ACTIVE, campaign.getStatus());
        com.fashionshop.be.domain.enums.VoucherAction.fromString("END_EARLY").applyTo(campaign);
        assertEquals(VoucherStatus.EXPIRED, campaign.getStatus());
        com.fashionshop.be.domain.enums.VoucherAction.fromString("cancel").applyTo(campaign);
        assertEquals(VoucherStatus.CANCELLED, campaign.getStatus());
        assertEquals(ErrorCode.INVALID_KEY,
                assertThrows(BusinessException.class,
                        () -> com.fashionshop.be.domain.enums.VoucherAction.fromString("UNKNOWN")).getErrorCode());
    }

    @Test
    void strictPaymentMethodPolicyEnumsReadOnlySnapshotReposAndAfterCommitEmailObserverMustHold() throws Exception {
        // 1. PaymentMethod.fromString enforces strict domain validation (defaults blank to COD, rejects unknown gateways)
        assertEquals(PaymentMethod.COD, PaymentMethod.fromString(null));
        assertEquals(PaymentMethod.COD, PaymentMethod.fromString("   "));
        assertEquals(PaymentMethod.VNPAY, PaymentMethod.fromString(" vnpay "));
        assertEquals(PaymentMethod.BANK_TRANSFER, PaymentMethod.fromString("bank_transfer"));
        assertEquals(ErrorCode.PAYMENT_INVALID,
                assertThrows(BusinessException.class, () -> PaymentMethod.fromString("MOMO_UNKNOWN")).getErrorCode());

        // 2. VoucherPhase & OrderStatus encapsulate display/dashboard labels (eliminating external switch-cases)
        assertEquals("Đã hủy", VoucherPhase.CANCELLED.getDisplayName());
        assertEquals("Đã kết thúc", VoucherPhase.ENDED.getDisplayName());
        assertEquals("Sắp diễn ra", VoucherPhase.UPCOMING.getDisplayName());
        assertEquals("Đang diễn ra", VoucherPhase.RUNNING.getDisplayName());

        assertEquals("pending", OrderStatus.PENDING.getDashboardStatusKey());
        assertEquals("pending", OrderStatus.PROCESSING.getDashboardStatusKey());
        assertEquals("shipping", OrderStatus.SHIPPING.getDashboardStatusKey());
        assertEquals("completed", OrderStatus.COMPLETED.getDashboardStatusKey());
        assertEquals("cancelled", OrderStatus.CANCELLED.getDashboardStatusKey());

        // 3. Composition child snapshot repositories (OrderItemRepository & StockImportItemRepository)
        // must be read-only Spring Data Repositories (zero save/delete mutators exposed outside Aggregate Roots)
        for (Class<?> readOnlyRepo : List.of(
                com.fashionshop.be.repository.OrderItemRepository.class,
                com.fashionshop.be.repository.StockImportItemRepository.class
        )) {
            assertFalse(org.springframework.data.jpa.repository.JpaRepository.class.isAssignableFrom(readOnlyRepo),
                    readOnlyRepo.getSimpleName() + " must not extend JpaRepository to prevent Aggregate Root write bypass");
            boolean exposesWriteMutators = Arrays.stream(readOnlyRepo.getMethods())
                    .anyMatch(m -> m.getName().startsWith("save") || m.getName().startsWith("delete"));
            assertFalse(exposesWriteMutators,
                    readOnlyRepo.getSimpleName() + " must be strictly read-only without save*/delete* methods");
        }

        // 4. EmailService OrderStatusChangedEvent observer must run AFTER_COMMIT to avoid sending emails on rolled-back transactions
        java.lang.reflect.Method emailListener = com.fashionshop.be.service.EmailService.class
                .getMethod("onOrderStatusChanged", OrderStatusChangedEvent.class);
        org.springframework.transaction.event.TransactionalEventListener txListener =
                emailListener.getAnnotation(org.springframework.transaction.event.TransactionalEventListener.class);
        assertNotNull(txListener, "EmailService.onOrderStatusChanged must use @TransactionalEventListener");
        assertEquals(org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT, txListener.phase(),
                "EmailService must dispatch completion emails only AFTER_COMMIT");
    }

    @Test
    void genderEnumDedicatedMapperPackageDtoSeparationAndCleanServicesMustHold() throws Exception {
        // 1. Gender Domain Policy Enum & User field type safety
        assertEquals(com.fashionshop.be.domain.enums.Gender.FEMALE, com.fashionshop.be.domain.enums.Gender.fromString(null));
        assertEquals(com.fashionshop.be.domain.enums.Gender.FEMALE, com.fashionshop.be.domain.enums.Gender.fromString("   "));
        assertEquals(com.fashionshop.be.domain.enums.Gender.MALE, com.fashionshop.be.domain.enums.Gender.fromString("  nam "));
        assertEquals(com.fashionshop.be.domain.enums.Gender.MALE, com.fashionshop.be.domain.enums.Gender.fromString("male"));
        assertEquals(com.fashionshop.be.domain.enums.Gender.OTHER, com.fashionshop.be.domain.enums.Gender.fromString("Khác"));
        assertEquals(com.fashionshop.be.domain.enums.Gender.OTHER, com.fashionshop.be.domain.enums.Gender.fromString("khac"));
        assertEquals(com.fashionshop.be.domain.enums.Gender.OTHER, com.fashionshop.be.domain.enums.Gender.fromString("OTHER"));
        assertEquals("Nữ", com.fashionshop.be.domain.enums.Gender.FEMALE.getDisplayName());
        assertEquals("Nam", com.fashionshop.be.domain.enums.Gender.MALE.getDisplayName());
        assertEquals("Khác", com.fashionshop.be.domain.enums.Gender.OTHER.getDisplayName());

        assertEquals(com.fashionshop.be.domain.enums.Gender.class, User.class.getDeclaredField("gender").getType(),
                "User.gender must use type-safe Gender enum instead of raw String");

        User typedUser = User.builder()
                .email("gender-enum@luxe.vn")
                .passwordHash("hashed")
                .fullName("Trần Bảo Nam")
                .gender(com.fashionshop.be.domain.enums.Gender.MALE)
                .build();
        assertEquals(com.fashionshop.be.domain.enums.Gender.MALE, typedUser.getGender());
        typedUser.updateProfile("Trần Bảo Nam", "0901234567", null, null, null);
        assertEquals(com.fashionshop.be.domain.enums.Gender.MALE, typedUser.getGender(),
                "Null gender on partial updateProfile must preserve existing gender");
        typedUser.updateProfile("Trần Bảo Nam", "0901234567", com.fashionshop.be.domain.enums.Gender.OTHER, null, null);
        assertEquals(com.fashionshop.be.domain.enums.Gender.OTHER, typedUser.getGender());

        // 2. Dedicated mapper package (Package Cohesion) & reusable CatalogMapper.toVariantDto(...)
        for (String legacyServiceMapper : List.of(
                "com.fashionshop.be.service.CatalogMapper",
                "com.fashionshop.be.service.OrderMapper",
                "com.fashionshop.be.service.UserMapper",
                "com.fashionshop.be.service.StockImportMapper"
        )) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName(legacyServiceMapper),
                    legacyServiceMapper + " must be moved out of service into dedicated com.fashionshop.be.mapper package");
        }

        Category cat = Category.builder().name("Nam").slug("nam").isActive(true).build();
        Product prod = Product.builder()
                .category(cat)
                .name("Áo Polo Nam")
                .slug("ao-polo-nam")
                .basePrice(new BigDecimal("650000"))
                .isActive(true)
                .build();
        ProductColor navy = ProductColor.builder()
                .color(Color.builder().name("Xanh Navy").hexCode("#1B365D").build())
                .isActive(true)
                .build();
        navy.addImage(ProductImage.builder().imageUrl("/img/polo-navy.jpg").displayOrder(0).build());
        ProductVariant variantL = ProductVariant.builder()
                .size(Size.builder().name("L").sortOrder(3).build())
                .sku("POLO-NAVY-L")
                .price(new BigDecimal("650000"))
                .costPrice(new BigDecimal("350000"))
                .stock(4)
                .build();
        navy.addVariant(variantL);
        prod.addProductColor(navy);

        com.fashionshop.be.mapper.CatalogMapper dedicatedCatalogMapper = new com.fashionshop.be.mapper.CatalogMapper();
        var publicVariantDto = dedicatedCatalogMapper.toVariantDto(variantL, false);
        assertNull(publicVariantDto.getCostPrice(), "Storefront toVariantDto must hide internal costPrice");
        var adminVariantDto = dedicatedCatalogMapper.toVariantDto(variantL, true);
        assertEquals(0, new BigDecimal("350000").compareTo(adminVariantDto.getCostPrice()));
        assertEquals("/img/polo-navy.jpg", adminVariantDto.getImageUrl());
        assertEquals("Áo Polo Nam", adminVariantDto.getProductName());

        // 3. DTO separation: PaymentService must not declare inner @Data DTO classes (VnPayCallbackResult belongs in OrderDtos)
        assertEquals(0, com.fashionshop.be.service.PaymentService.class.getDeclaredClasses().length,
                "PaymentService must not embed inner DTO classes; VnPayCallbackResult belongs in dto package");
        assertNotNull(com.fashionshop.be.dto.OrderDtos.VnPayCallbackResult.builder().success(true).orderCode("ORD-1").build());

        // 4. Clean Application Services: AuthService & CatalogService must not expose leftover static pass-through methods
        boolean authHasPublicStaticMethods = Arrays.stream(com.fashionshop.be.service.AuthService.class.getDeclaredMethods())
                .anyMatch(m -> Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers()));
        assertFalse(authHasPublicStaticMethods, "AuthService must not expose leftover static helper methods");

        boolean catalogHasPublicStaticMethods = Arrays.stream(com.fashionshop.be.service.CatalogService.class.getDeclaredMethods())
                .anyMatch(m -> Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers()));
        assertFalse(catalogHasPublicStaticMethods, "CatalogService must not expose leftover static helper methods");
    }

    @Test
    void pureCartMapperAndAfterCommitIsolatedNotificationObserverMustHold() throws Exception {
        // 1. SRP: CartMapper must live in com.fashionshop.be.mapper with zero Repository dependencies,
        // and CartService must delegate DTO conversion to CartMapper instead of private toCartResponseDto
        Class<?> cartMapperClass = org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> Class.forName("com.fashionshop.be.mapper.CartMapper"),
                "CartMapper must exist in dedicated com.fashionshop.be.mapper package"
        );
        boolean cartMapperHasRepositories = Arrays.stream(cartMapperClass.getDeclaredFields())
                .anyMatch(f -> f.getType().getName().startsWith("com.fashionshop.be.repository."));
        assertFalse(cartMapperHasRepositories, "CartMapper must be a pure mapper without Repository dependencies");

        boolean cartServiceInjectsCartMapper = Arrays.stream(com.fashionshop.be.service.CartService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == cartMapperClass);
        assertTrue(cartServiceInjectsCartMapper, "CartService must inject CartMapper (SRP)");

        boolean cartServiceEmbedsDtoMapping = Arrays.stream(com.fashionshop.be.service.CartService.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("toCartResponseDto"));
        assertFalse(cartServiceEmbedsDtoMapping, "CartService must delegate toCartResponseDto to CartMapper");

        // Verify CartMapper pure transformation behavior on domain Cart aggregate
        Category cat = Category.builder().name("Nữ").slug("nu").isActive(true).build();
        Product dress = Product.builder()
                .category(cat)
                .name("Đầm Lụa Satin")
                .slug("dam-lua-satin")
                .basePrice(new BigDecimal("1000000"))
                .discountPercent(20)
                .isActive(true)
                .build();
        ReflectionTestUtils.setField(dress, "id", 11L);
        ProductColor rubyColor = ProductColor.builder()
                .color(Color.builder().name("Đỏ Ruby").hexCode("#A61C1C").build())
                .isActive(true)
                .build();
        ReflectionTestUtils.setField(rubyColor, "id", 22L);
        rubyColor.addImage(ProductImage.builder().imageUrl("/img/satin-ruby.jpg").displayOrder(0).build());
        ProductVariant variantS = ProductVariant.builder()
                .size(Size.builder().name("S").sortOrder(1).build())
                .sku("DLS-RUBY-S")
                .price(BigDecimal.ZERO)
                .stock(8)
                .build();
        ReflectionTestUtils.setField(variantS, "id", 33L);
        rubyColor.addVariant(variantS);
        dress.addProductColor(rubyColor);

        User owner = User.builder().email("mapper@luxe.vn").passwordHash("h").fullName("Cart Owner").build();
        Cart cart = Cart.builder().user(owner).build();
        cart.addOrIncreaseVariant(variantS, 2);

        Object mapperInstance = cartMapperClass.getDeclaredConstructor().newInstance();
        com.fashionshop.be.dto.CartDtos.CartResponseDto mappedCart =
                (com.fashionshop.be.dto.CartDtos.CartResponseDto) cartMapperClass
                        .getMethod("toCartResponseDto", Cart.class)
                        .invoke(mapperInstance, cart);

        assertEquals(1, mappedCart.getItems().size());
        assertEquals(2, mappedCart.getTotalItems());
        assertEquals(0, new BigDecimal("1600000").compareTo(mappedCart.getTotalPrice()));
        assertEquals("/img/satin-ruby.jpg", mappedCart.getItems().get(0).getImageUrl());
        assertEquals("Đỏ Ruby", mappedCart.getItems().get(0).getColorName());
        assertEquals("S", mappedCart.getItems().get(0).getSizeName());

        // 2. Observer Transaction Isolation: NotificationService.onOrderStatusChanged must run AFTER_COMMIT
        // and isolate persistence inside a PROPAGATION_REQUIRES_NEW TransactionTemplate
        java.lang.reflect.Method notifListener = com.fashionshop.be.service.NotificationService.class
                .getMethod("onOrderStatusChanged", OrderStatusChangedEvent.class);
        org.springframework.transaction.event.TransactionalEventListener notifTxEvent =
                notifListener.getAnnotation(org.springframework.transaction.event.TransactionalEventListener.class);
        assertNotNull(notifTxEvent, "NotificationService.onOrderStatusChanged must use @TransactionalEventListener");
        assertEquals(org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT, notifTxEvent.phase(),
                "NotificationService must persist order notifications AFTER_COMMIT");
        assertTrue(notifTxEvent.fallbackExecution(),
                "NotificationService must enable fallbackExecution for non-transactional event publishers");

        boolean hasIsolatedRequiresNewTemplate = Arrays.stream(com.fashionshop.be.service.NotificationService.class.getDeclaredFields())
                .anyMatch(f -> f.getType() == org.springframework.transaction.support.TransactionTemplate.class);
        assertTrue(hasIsolatedRequiresNewTemplate,
                "NotificationService must isolate AFTER_COMMIT persistence via REQUIRES_NEW TransactionTemplate");
    }

    @Test
    void voucherTerminalStateGuardsSizeInformationExpertAndUnifiedPureMappersMustHold() throws Exception {
        // 1. Voucher State Machine Invariants: CANCELLED is a strict terminal state matching UML diagram 6.2
        LocalDateTime now = LocalDateTime.now();
        Voucher cancelledVoucher = Voucher.createCampaign(
                "TERM100",
                "Chiến dịch hủy",
                DiscountType.FIXED_AMOUNT,
                new BigDecimal("100000"),
                new BigDecimal("500000"),
                null,
                now.plusDays(1),
                now.plusDays(7),
                10,
                now
        );
        cancelledVoucher.cancel();
        assertEquals(VoucherStatus.CANCELLED, cancelledVoucher.getStatus());

        assertEquals(ErrorCode.VOUCHER_CANCELLED,
                assertThrows(BusinessException.class, cancelledVoucher::startNow).getErrorCode(),
                "Terminal CANCELLED voucher must reject startNow()");
        assertEquals(ErrorCode.VOUCHER_CANCELLED,
                assertThrows(BusinessException.class, cancelledVoucher::endEarly).getErrorCode(),
                "Terminal CANCELLED voucher must reject endEarly()");
        assertEquals(ErrorCode.VOUCHER_CANCELLED,
                assertThrows(BusinessException.class, cancelledVoucher::consumeUsage).getErrorCode(),
                "Terminal CANCELLED voucher must reject consumeUsage()");
        assertEquals(ErrorCode.VOUCHER_CANCELLED,
                assertThrows(BusinessException.class, () -> cancelledVoucher.updateUsageLimit(50)).getErrorCode(),
                "Terminal CANCELLED voucher must reject updateUsageLimit()");
        assertEquals(ErrorCode.VOUCHER_CANCELLED,
                assertThrows(BusinessException.class, () -> cancelledVoucher.updateDetails(
                        "TERM100", "Sửa sau hủy", DiscountType.FIXED_AMOUNT,
                        new BigDecimal("100000"), BigDecimal.ZERO, null,
                        now.plusDays(1), now.plusDays(7), 20, now
                )).getErrorCode(),
                "Terminal CANCELLED voucher must reject updateDetails()");

        // Ended/expired voucher must reject startNow() instead of resurrecting past endDate
        Voucher endedVoucher = Voucher.createCampaign(
                "ENDED50",
                "Chiến dịch kết thúc sớm",
                DiscountType.FIXED_AMOUNT,
                new BigDecimal("50000"),
                BigDecimal.ZERO,
                null,
                now.minusHours(2),
                now.plusDays(3),
                10,
                now
        );
        endedVoucher.endEarly();
        assertEquals(VoucherStatus.EXPIRED, endedVoucher.getStatus());
        assertEquals(ErrorCode.VOUCHER_EXPIRED,
                assertThrows(BusinessException.class, endedVoucher::startNow).getErrorCode(),
                "Expired voucher must reject startNow()");

        // 2. GRASP Information Expert on Size: Size owns default apparel sort-order policy, removing switch from AttributeService
        java.lang.reflect.Method sizeDefaultOrderMethod = org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> Size.class.getMethod("resolveDefaultSortOrder", String.class),
                "Size entity must encapsulate resolveDefaultSortOrder(String) as Information Expert"
        );
        assertEquals(1, sizeDefaultOrderMethod.invoke(null, " xs "));
        assertEquals(2, sizeDefaultOrderMethod.invoke(null, "s"));
        assertEquals(3, sizeDefaultOrderMethod.invoke(null, "M"));
        assertEquals(4, sizeDefaultOrderMethod.invoke(null, "L"));
        assertEquals(5, sizeDefaultOrderMethod.invoke(null, "xl"));
        assertEquals(6, sizeDefaultOrderMethod.invoke(null, "XXL"));
        assertEquals(10, sizeDefaultOrderMethod.invoke(null, "FREESIZE"));

        boolean attributeServiceHasSizeOrderHelper = Arrays.stream(com.fashionshop.be.service.AttributeService.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("resolveDefaultSizeOrder"));
        assertFalse(attributeServiceHasSizeOrderHelper,
                "AttributeService must delegate size ordering policy to Size.resolveDefaultSortOrder(...)");

        // 3. Complete Pure Mapper Cohesion: NotificationMapper, ContactMapper, BannerMapper + CatalogMapper/UserMapper extensions
        for (String mapperFqcn : List.of(
                "com.fashionshop.be.mapper.NotificationMapper",
                "com.fashionshop.be.mapper.ContactMapper",
                "com.fashionshop.be.mapper.BannerMapper"
        )) {
            Class<?> mapperCls = org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                    () -> Class.forName(mapperFqcn),
                    mapperFqcn + " must exist in dedicated com.fashionshop.be.mapper package"
            );
            boolean hasRepoField = Arrays.stream(mapperCls.getDeclaredFields())
                    .anyMatch(f -> f.getType().getName().startsWith("com.fashionshop.be.repository."));
            assertFalse(hasRepoField, mapperCls.getSimpleName() + " must be a pure mapper with zero Repository dependencies");
        }

        for (Class<?> cleanedService : List.of(
                com.fashionshop.be.service.NotificationService.class,
                com.fashionshop.be.service.ContactService.class,
                com.fashionshop.be.service.BannerService.class,
                com.fashionshop.be.service.AdminCustomerService.class
        )) {
            boolean embedsPrivateMapper = Arrays.stream(cleanedService.getDeclaredMethods())
                    .anyMatch(m -> m.getName().equals("toDto")
                            || m.getName().equals("mapToDto")
                            || m.getName().equals("buildCustomerDto"));
            assertFalse(embedsPrivateMapper,
                    cleanedService.getSimpleName() + " must delegate DTO transformation to com.fashionshop.be.mapper");
        }
    }

    @Test
    void vietnameseValidationConventionsMustHoldAcrossDtosAndNormalizers() {
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();

            // 1. Vietnamese person names: NFD combining marks, ethnic punctuation (H'Hen Niê), and up to 50 chars
            String nfdName = java.text.Normalizer.normalize("Nguyễn Thị Huyền Trang", java.text.Normalizer.Form.NFD);
            assertEquals("Nguyễn Thị Huyền Trang",
                    com.fashionshop.be.service.SlugUtils.normalizePersonName("  " + nfdName + "  "));

            var validContact = new com.fashionshop.be.dto.ContactDtos.CreateContactRequest(
                    nfdName, "trang@luxe.vn", "0912345678", "Tư vấn size", "Cho mình hỏi mẫu đầm này còn size M không?"
            );
            assertTrue(validator.validate(validContact).isEmpty(), "NFD Vietnamese name must pass DTO validation");

            var ethnicNameContact = new com.fashionshop.be.dto.ContactDtos.CreateContactRequest(
                    "H'Hen Niê", "hhen@luxe.vn", "0987654321", "Hỗ trợ đơn hàng", "Mình cần kiểm tra thời gian giao hàng."
            );
            assertTrue(validator.validate(ethnicNameContact).isEmpty(), "Ethnic Vietnamese name with apostrophe must pass");

            var longVnNameContact = new com.fashionshop.be.dto.ContactDtos.CreateContactRequest(
                    "Nguyễn Ngọc Hoàng Huyền Phương Thảo Linh Đan", "dan@luxe.vn", "0901234567", "Tư vấn", "Nội dung liên hệ hợp lệ từ 10 ký tự."
            );
            assertTrue(validator.validate(longVnNameContact).isEmpty(), "44-char Vietnamese full name must pass 50-char limit");

            var invalidPunctOnlyName = new com.fashionshop.be.dto.ContactDtos.CreateContactRequest(
                    "---", "bad@luxe.vn", "0901234567", "Tư vấn", "Nội dung liên hệ hợp lệ từ 10 ký tự."
            );
            assertFalse(validator.validate(invalidPunctOnlyName).isEmpty(), "Punctuation-only name without letters must fail");

            // 2. Vietnamese fashion attributes: FREE SIZE allowed, numeric-only Color rejected
            var freeSizeDto = com.fashionshop.be.dto.CatalogDtos.SizeDto.builder()
                    .name("FREE SIZE")
                    .sortOrder(99)
                    .build();
            assertTrue(validator.validate(freeSizeDto).isEmpty(), "FREE SIZE with single space must pass SizeDto validation");

            var numericColorDto = com.fashionshop.be.dto.CatalogDtos.ColorDto.builder()
                    .name("12345")
                    .hexCode("#111111")
                    .build();
            assertFalse(validator.validate(numericColorDto).isEmpty(), "Numeric-only color name must fail ColorDto validation");

            var validVnColorDto = com.fashionshop.be.dto.CatalogDtos.ColorDto.builder()
                    .name("Đỏ đô")
                    .hexCode("#800020")
                    .build();
            assertTrue(validator.validate(validVnColorDto).isEmpty());

            // 3. VNĐ integer currency & Voucher minOrder / date range rules
            var fractionalImportItem = new com.fashionshop.be.dto.AdminDtos.StockImportItemRequest(
                    1L, 10, new BigDecimal("150000.5")
            );
            assertFalse(validator.validate(fractionalImportItem).isEmpty(), "Fractional VNĐ unitCost must fail @Digits(fraction=0)");

            LocalDateTime start = LocalDateTime.now().plusHours(1);
            var oddMinOrderVoucher = new com.fashionshop.be.dto.OrderDtos.VoucherUpsertRequest(
                    "SALE50K", "Giảm 50K", "FIXED_AMOUNT",
                    new BigDecimal("50000"), new BigDecimal("500"), null,
                    start, start.plusDays(7), 100
            );
            assertFalse(validator.validate(oddMinOrderVoucher).isEmpty(), "Sub-1000đ positive minOrderValue (500đ) must fail");

            var zeroStartEndVoucher = new com.fashionshop.be.dto.OrderDtos.VoucherUpsertRequest(
                    "SALE50K", "Giảm 50K", "FIXED_AMOUNT",
                    new BigDecimal("50000"), BigDecimal.ZERO, null,
                    start, start, 100
            );
            assertFalse(validator.validate(zeroStartEndVoucher).isEmpty(), "endDate equal to startDate must fail");

            var validVoucherReq = new com.fashionshop.be.dto.OrderDtos.VoucherUpsertRequest(
                    "SALE50K", "Giảm 50K", "FIXED_AMOUNT",
                    new BigDecimal("50000"), new BigDecimal("200000"), null,
                    start, start.plusDays(7), 100
            );
            assertTrue(validator.validate(validVoucherReq).isEmpty());

            // 4. SyncCartRequest caps item quantity at 50
            var overLimitSync = new com.fashionshop.be.dto.CartDtos.SyncCartRequest(
                    List.of(new com.fashionshop.be.dto.CartDtos.SyncCartItem(1L, 51))
            );
            assertFalse(validator.validate(overLimitSync).isEmpty(), "SyncCartItem with quantity > 50 must fail");
        }
    }
}
