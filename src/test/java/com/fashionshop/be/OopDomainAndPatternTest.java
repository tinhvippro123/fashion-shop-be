package com.fashionshop.be;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.OrderItem;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductImage;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.enums.DiscountType;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.VoucherStatus;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.pattern.discount.DiscountStrategy;
import com.fashionshop.be.pattern.discount.DiscountStrategyFactory;
import com.fashionshop.be.pattern.discount.FixedAmountDiscountStrategy;
import com.fashionshop.be.pattern.discount.PercentageDiscountStrategy;
import com.fashionshop.be.pattern.payment.BankTransferPaymentStrategy;
import com.fashionshop.be.pattern.payment.CodPaymentStrategy;
import com.fashionshop.be.pattern.payment.PaymentInitResult;
import com.fashionshop.be.pattern.payment.PaymentStrategyFactory;
import com.fashionshop.be.service.SlugUtils;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
        rootNu.setId(1L);
        Category aoNu = Category.builder().name("Áo Nữ").slug("ao-nu").isActive(true).build();
        aoNu.setId(2L);
        Category soMiNu = Category.builder().name("Áo Sơ Mi Nữ").slug("ao-so-mi-nu").isActive(true).build();
        soMiNu.setId(3L);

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

        fixedVoucher.setUsageLimit(1);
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
}
