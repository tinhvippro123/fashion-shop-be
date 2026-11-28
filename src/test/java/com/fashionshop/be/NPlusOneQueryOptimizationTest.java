package com.fashionshop.be;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CartDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.ReviewRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.service.AccountService;
import com.fashionshop.be.service.AdminCustomerService;
import com.fashionshop.be.service.AdminProductService;
import com.fashionshop.be.service.CartService;
import com.fashionshop.be.service.OrderService;
import com.fashionshop.be.service.ReviewService;
import com.fashionshop.be.service.StockImportService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class NPlusOneQueryOptimizationTest {

    @Autowired
    private AdminCustomerService adminCustomerService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private CartService cartService;

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private StockImportService stockImportService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminGetAllCustomersShouldBatchAggregateOrderStatsWithoutNPlusOneQueries() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User goldBuyer = userRepository.save(User.builder()
                .email("gold-" + suffix + "@luxe.vn")
                .passwordHash("hashed")
                .fullName("Khách Vàng Batch")
                .phone("0901112222")
                .role(Role.CUSTOMER)
                .build());

        orderRepository.save(Order.builder()
                .orderCode("ORD-GOLD-OK-" + suffix)
                .user(goldBuyer)
                .recipientName("Khách Vàng Batch")
                .recipientPhone("0901112222")
                .shippingAddress("123 Lê Lợi, Q.1, TP.HCM")
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.PAID)
                .status(OrderStatus.COMPLETED)
                .subtotal(new BigDecimal("2500000"))
                .totalAmount(new BigDecimal("2500000"))
                .build());

        orderRepository.save(Order.builder()
                .orderCode("ORD-GOLD-CAN-" + suffix)
                .user(goldBuyer)
                .recipientName("Khách Vàng Batch")
                .recipientPhone("0901112222")
                .shippingAddress("123 Lê Lợi, Q.1, TP.HCM")
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.UNPAID)
                .status(OrderStatus.CANCELLED)
                .subtotal(new BigDecimal("900000"))
                .totalAmount(new BigDecimal("900000"))
                .build());

        for (int i = 1; i <= 8; i++) {
            userRepository.save(User.builder()
                    .email("member-" + i + "-" + suffix + "@luxe.vn")
                    .passwordHash("hashed")
                    .fullName("Khách Thứ " + i)
                    .role(Role.CUSTOMER)
                    .build());
        }

        Statistics stats = enableAndResetHibernateStats();

        List<AdminDtos.CustomerDto> customers = adminCustomerService.getAllCustomers();

        long executedStatements = stats.getPrepareStatementCount();
        assertTrue(customers.size() >= 9);

        AdminDtos.CustomerDto goldDto = customers.stream()
                .filter(c -> goldBuyer.getEmail().equals(c.getEmail()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, goldDto.getTotalOrders(), "Total orders must include all orders placed by customer");
        assertEquals(0, new BigDecimal("2500000").compareTo(goldDto.getTotalSpentRaw()),
                "Total spent must exclude CANCELLED orders");
        assertEquals("Vàng", goldDto.getTier());

        assertTrue(executedStatements <= 3,
                "Expected at most 3 SQL statements for getAllCustomers(), but executed " + executedStatements + " (N+1 detected)");
    }

    @Test
    void getMyWishlistShouldBatchLoadProductsAndStatsWithoutPerProductQueries() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "wishlist-" + suffix + "@luxe.vn";
        userRepository.save(User.builder()
                .email(email)
                .passwordHash("hashed")
                .fullName("Khách Yêu Thích")
                .role(Role.CUSTOMER)
                .build());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        email, null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );

        List<Long> productIds = productRepository.findByIsActiveTrueOrderByCreatedAtDesc()
                .stream()
                .limit(8)
                .map(p -> p.getId())
                .toList();
        assertTrue(productIds.size() >= 6, "Expected at least 6 active seeded products");

        for (Long productId : productIds) {
            accountService.toggleWishlist(productId);
        }

        Statistics stats = enableAndResetHibernateStats();

        List<CatalogDtos.ProductResponseDto> wishlist = accountService.getMyWishlist();

        long executedStatements = stats.getPrepareStatementCount();
        assertEquals(productIds.size(), wishlist.size());
        assertNull(wishlist.get(0).getProductColors().get(0).getVariants().get(0).getCostPrice(),
                "Customer wishlist DTO must still hide internal variant costPrice");

        assertTrue(executedStatements <= 10,
                "Expected bounded batch SQL statements (<= 10) for getMyWishlist() with "
                        + productIds.size() + " items, but executed " + executedStatements + " (N+1 detected)");
    }

    @Test
    void syncCartShouldBatchLoadVariantsInsteadOfQueryingPerItem() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "cart-sync-" + suffix + "@luxe.vn";
        User buyer = userRepository.save(User.builder()
                .email(email)
                .passwordHash("hashed")
                .fullName("Khách Đồng Bộ Giỏ")
                .role(Role.CUSTOMER)
                .build());
        cartService.getOrCreateCart(buyer);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        email, null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );

        List<CartDtos.SyncCartItem> syncItems = adminProductService.getAllVariantsForImport().stream()
                .filter(v -> v.getStock() > 0)
                .limit(8)
                .map(v -> new CartDtos.SyncCartItem(v.getId(), 1))
                .toList();
        assertTrue(syncItems.size() >= 6, "Expected at least 6 purchasable variants");

        Statistics stats = enableAndResetHibernateStats();

        CartDtos.CartResponseDto synced = cartService.syncCart(new CartDtos.SyncCartRequest(syncItems));

        long selectStatements = countSelectStatements(stats);
        assertEquals(syncItems.size(), synced.getItems().size());
        assertTrue(selectStatements <= 5,
                "Expected bounded SELECT queries (<= 5) for syncCart() with "
                        + syncItems.size() + " items, but executed " + selectStatements + " SELECTs (per-item N+1 detected)");
    }

    @Test
    void adminUpsertProductWithManyVariantsShouldBatchResolveAttributesSkusAndHistory() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@luxe.vn", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        List<String> colors = List.of("Đen", "Trắng", "Kem");
        List<String> sizes = List.of("S", "M", "L", "XL");
        List<CatalogDtos.AdminVariantPayloadDto> twelveVariants = new ArrayList<>();
        for (String color : colors) {
            for (String size : sizes) {
                twelveVariants.add(CatalogDtos.AdminVariantPayloadDto.builder()
                        .price(new BigDecimal("850000"))
                        .costPrice(new BigDecimal("450000"))
                        .stock(0)
                        .options(Map.of("Màu sắc", color, "Kích thước", size))
                        .image("/img/nplus1-" + suffix + ".jpg")
                        .build());
            }
        }

        CatalogDtos.AdminProductUpsertRequest createReq = CatalogDtos.AdminProductUpsertRequest.builder()
                .name("Đầm Kiểm Thử Batch " + suffix)
                .description("Kiểm thử chống N+1 khi lưu ma trận biến thể")
                .price(new BigDecimal("850000"))
                .discountPercent(10)
                .isNew(true)
                .isBestSeller(false)
                .sku("NP1-" + suffix)
                .category("nu")
                .brand("LUXE")
                .images(List.of("/img/nplus1-" + suffix + ".jpg"))
                .variants(twelveVariants)
                .status("active")
                .build();

        Statistics stats = enableAndResetHibernateStats();
        CatalogDtos.ProductResponseDto created = adminProductService.createAdminProduct(createReq);
        long createSelects = countSelectStatements(stats);

        assertEquals(12, created.getAdminVariants().size());
        assertTrue(createSelects <= 10,
                "Expected bounded SELECT queries (<= 10) when creating product with 12 variants, but executed "
                        + createSelects + " SELECTs (N+1 attribute/SKU lookup detected)");

        // Shrink 12 variants down to 2 variants (removing 10 variants -> must batch-check OrderItem & StockImportItem history)
        List<CatalogDtos.AdminVariantPayloadDto> twoRemaining = created.getAdminVariants().subList(0, 2);
        CatalogDtos.AdminProductUpsertRequest updateReq = CatalogDtos.AdminProductUpsertRequest.builder()
                .name("Đầm Kiểm Thử Batch " + suffix)
                .description("Thu gọn ma trận biến thể")
                .price(new BigDecimal("890000"))
                .discountPercent(10)
                .isNew(true)
                .isBestSeller(false)
                .sku("NP1-" + suffix)
                .category("nu")
                .brand("LUXE")
                .images(List.of("/img/nplus1-" + suffix + ".jpg"))
                .variants(twoRemaining)
                .status("active")
                .build();

        stats.clear();
        CatalogDtos.ProductResponseDto updated = adminProductService.updateAdminProduct(created.getId(), updateReq);
        long updateSelects = countSelectStatements(stats);

        assertEquals(2, updated.getAdminVariants().size());
        assertTrue(updateSelects <= 14,
                "Expected bounded SELECT queries (<= 14) when removing 10 variants on update, but executed "
                        + updateSelects + " SELECTs (N+1 history/cart check detected)");
    }

    @Test
    void readAllReviewsVariantsAndStockImportsShouldUseEntityGraphsWithoutSeparateAssociationBatches() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        List<Product> products = productRepository.findByIsActiveTrueOrderByCreatedAtDesc().stream().limit(4).toList();
        for (int i = 0; i < products.size(); i++) {
            User reviewer = userRepository.save(User.builder()
                    .email("rev-" + i + "-" + suffix + "@luxe.vn")
                    .passwordHash("hashed")
                    .fullName("Người Đánh Giá " + i)
                    .role(Role.CUSTOMER)
                    .build());
            reviewRepository.save(Review.builder()
                    .user(reviewer)
                    .product(products.get(i))
                    .rating(5)
                    .comment("Sản phẩm tuyệt vời " + i)
                    .isVisible(true)
                    .build());
        }

        List<ProductVariant> variants = productVariantRepository.findAll().stream().limit(3).toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@luxe.vn", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );
        stockImportService.createStockImport(new AdminDtos.CreateStockImportRequest(
                "Xưởng May Kiểm Thử",
                "Phiếu nhập kiểm thử EntityGraph",
                variants.stream()
                        .map(v -> new AdminDtos.StockImportItemRequest(v.getId(), 2, new BigDecimal("300000")))
                        .toList()
        ));

        Statistics stats = enableAndResetHibernateStats();
        List<CatalogDtos.ReviewDto> allReviews = reviewService.getAllReviews();
        long reviewStatements = stats.getPrepareStatementCount();
        assertFalse(allReviews.isEmpty());
        assertEquals(1, reviewStatements,
                "Expected 1 JOIN query for getAllReviews() via @EntityGraph, but executed " + reviewStatements);

        stats.clear();
        List<CatalogDtos.VariantDto> importVariants = adminProductService.getAllVariantsForImport();
        long variantStatements = stats.getPrepareStatementCount();
        assertFalse(importVariants.isEmpty());
        assertTrue(variantStatements <= 2,
                "Expected <= 2 queries for getAllVariantsForImport() via @EntityGraph, but executed " + variantStatements);

        stats.clear();
        List<AdminDtos.StockImportResponseDto> imports = stockImportService.getAllStockImports();
        long importStatements = stats.getPrepareStatementCount();
        assertFalse(imports.isEmpty());
        assertEquals(1, importStatements,
                "Expected 1 JOIN query for getAllStockImports() via @EntityGraph, but executed " + importStatements);
    }

    @Test
    void ordersCheckoutStockImportAndAddToCartShouldExecuteBoundedQueriesWithoutPerItemNPlusOne() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String buyerEmail = "nplus1-buyer-" + suffix + "@luxe.vn";
        User buyer = userRepository.save(User.builder()
                .email(buyerEmail)
                .passwordHash("hashed")
                .fullName("Khách Kiểm Thử N+1")
                .phone("0901234567")
                .role(Role.CUSTOMER)
                .build());
        cartService.getOrCreateCart(buyer);

        // Ensure at least 6 variants have generous stock before testing multi-item checkout & stock import
        List<Long> sixVariantIds = adminProductService.getAllVariantsForImport().stream()
                .limit(6)
                .map(CatalogDtos.VariantDto::getId)
                .toList();
        assertEquals(6, sixVariantIds.size(), "Expected at least 6 variants for N+1 test");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@luxe.vn", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        // 1. StockImportService.createStockImport with 6 variants must batch-lock & batch-fetch instead of per-item queries
        Statistics stats = enableAndResetHibernateStats();
        AdminDtos.StockImportResponseDto createdImport = stockImportService.createStockImport(
                new AdminDtos.CreateStockImportRequest(
                        "Xưởng May Batch N+1",
                        "Nhập 6 biến thể cùng lúc",
                        sixVariantIds.stream()
                                .map(vId -> new AdminDtos.StockImportItemRequest(vId, 20, new BigDecimal("350000")))
                                .toList()
                )
        );
        long stockImportSelects = countSelectStatements(stats);
        assertEquals(6, createdImport.getItems().size());
        assertTrue(stockImportSelects <= 4,
                "Expected <= 4 SELECT queries when importing 6 variants, but executed "
                        + stockImportSelects + " SELECTs (per-item N+1 lock/lazy query detected)");

        // 2. CartService.addToCart must load ProductVariant details via @EntityGraph without lazy N+1 hops
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        buyerEmail, null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );
        stats.clear();
        CartDtos.CartResponseDto addedCart = cartService.addToCart(
                new CartDtos.AddToCartRequest(sixVariantIds.get(0), 2)
        );
        long addToCartSelects = countSelectStatements(stats);
        assertEquals(2, addedCart.getTotalItems());
        assertTrue(addToCartSelects <= 4,
                "Expected <= 4 SELECT queries for addToCart(), but executed "
                        + addToCartSelects + " SELECTs (unfetched variant associations detected)");

        // 3. OrderService.createOrder with 6 distinct variants must batch-lock & batch-fetch instead of per-item queries
        List<com.fashionshop.be.dto.OrderDtos.CreateOrderItemRequest> sixOrderItems = sixVariantIds.stream()
                .map(vId -> new com.fashionshop.be.dto.OrderDtos.CreateOrderItemRequest(vId, 1))
                .toList();
        stats.clear();
        com.fashionshop.be.dto.OrderDtos.OrderResponseDto createdOrder = orderService.createOrder(
                new com.fashionshop.be.dto.OrderDtos.CreateOrderRequest(
                        "Khách Kiểm Thử N+1",
                        "0901234567",
                        buyerEmail,
                        "88 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP.HCM",
                        "COD",
                        null,
                        "Đơn kiểm thử batch lock",
                        sixOrderItems
                )
        );
        long createOrderSelects = countSelectStatements(stats);
        assertEquals(6, createdOrder.getItems().size());
        assertTrue(createOrderSelects <= 7,
                "Expected <= 7 SELECT queries when placing order with 6 variants, but executed "
                        + createOrderSelects + " SELECTs (per-item N+1 lock/lazy query detected)");

        // 4. OrderService.getAllAdminOrders must fetch orders + user + items + variants in 1 JOIN + 1 review query (<= 2 SELECTs)
        stats.clear();
        List<com.fashionshop.be.dto.OrderDtos.OrderResponseDto> adminOrders = orderService.getAllAdminOrders();
        long adminOrdersSelects = countSelectStatements(stats);
        assertFalse(adminOrders.isEmpty());
        assertTrue(adminOrdersSelects <= 2,
                "Expected <= 2 SELECT queries for getAllAdminOrders() via @EntityGraph, but executed "
                        + adminOrdersSelects + " SELECTs (unfetched order items/variants detected)");
    }

    private long countSelectStatements(Statistics stats) {
        return stats.getPrepareStatementCount()
                - stats.getEntityInsertCount()
                - stats.getEntityUpdateCount()
                - stats.getEntityDeleteCount();
    }

    private Statistics enableAndResetHibernateStats() {
        SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics stats = sessionFactory.getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        return stats;
    }
}
