package com.fashionshop.be;

import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.AuthDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.security.OtpPurpose;
import com.fashionshop.be.security.OtpService;
import com.fashionshop.be.service.AccountService;
import com.fashionshop.be.service.AdminManagementService;
import com.fashionshop.be.service.AnalyticsService;
import com.fashionshop.be.service.AuthService;
import com.fashionshop.be.service.CatalogService;
import com.fashionshop.be.service.OrderService;
import com.fashionshop.be.service.StockImportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class FashionBeApiIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private CatalogService catalogService;

    @Autowired
    private AdminManagementService adminManagementService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private StockImportService stockImportService;

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private OtpService otpService;

    @Test
    void fullEndToEndCatalogOrderCancellationAndStockImportFlow() {
        // 1. Verify DataInitializer seeded products & categories
        List<CatalogDtos.ProductResponseDto> products = catalogService.filterPublicProducts(
                null, null, null, null, null, null, null, null, null, null
        );
        assertTrue(products.size() >= 10, "Should seed at least 10 fashion products");

        // 1b. Test Registration with Email OTP, Gender & Date of Birth
        authService.sendRegisterOtp(
                new AuthDtos.SendOtpRequest("newmember@luxe.vn")
        );
        String otpCode = otpService.peekActiveOtp(OtpPurpose.REGISTER, "newmember@luxe.vn");
        assertNotNull(otpCode);
        assertEquals(6, otpCode.length());

        AuthDtos.AuthResponse regResp = authService.register(
                AuthDtos.RegisterRequest.builder()
                        .fullName("Phạm Thu Hà")
                        .email("newmember@luxe.vn")
                        .phone("0933445566")
                        .gender("FEMALE")
                        .dateOfBirth(java.time.LocalDate.of(2002, 6, 12))
                        .otpCode(otpCode)
                        .password("123456")
                        .province("TP. Hồ Chí Minh")
                        .district("Quận 1")
                        .ward("Phường Bến Nghé")
                        .streetAddress("88 Đồng Khởi")
                        .build()
        );
        assertNotNull(regResp.getToken());
        assertEquals("FEMALE", regResp.getUser().getGender());
        assertEquals("2002-06-12", regResp.getUser().getDateOfBirth());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "newmember@luxe.vn", null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );
        List<AuthDtos.AddressDto> regAddresses = accountService.getMyAddresses();
        assertEquals(1, regAddresses.size());
        assertTrue(regAddresses.get(0).isDefault());
        assertEquals("88 Đồng Khởi, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh", regAddresses.get(0).getFullAddress());

        // 2. Customer authentication
        AuthDtos.AuthResponse customerAuth = authService.login(
                new AuthDtos.LoginRequest("khachhang@gmail.com", "123456")
        );
        assertNotNull(customerAuth.getToken());
        assertFalse(customerAuth.getUser().isAdmin());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "khachhang@gmail.com", null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );

        // 3. Pick a variant, place order with WELCOME50 voucher, verify stock deducted
        Long variantId = products.get(0).getProductColors().get(0).getVariants().get(0).getId();
        ProductVariant beforeOrder = productVariantRepository.findById(variantId).orElseThrow();
        int initialStock = beforeOrder.getStock();

        OrderDtos.CreateOrderRequest orderReq = new OrderDtos.CreateOrderRequest(
                "Nguyễn Minh Anh",
                "0901234567",
                "khachhang@gmail.com",
                "68 Nguyễn Huệ, Quận 1, TP.HCM",
                "COD",
                "WELCOME50",
                "Giao giờ hành chính",
                List.of(new OrderDtos.CreateOrderItemRequest(variantId, 2))
        );
        OrderDtos.OrderResponseDto createdOrder = orderService.createOrder(orderReq);
        assertNotNull(createdOrder.getOrderCode());
        assertEquals(0, new BigDecimal("50000").compareTo(createdOrder.getDiscount()));

        ProductVariant afterOrder = productVariantRepository.findById(variantId).orElseThrow();
        assertEquals(initialStock - 2, afterOrder.getStock());

        // 4. Cancel order -> verify stock restored via OOP Encapsulation
        OrderDtos.OrderResponseDto cancelledOrder = orderService.cancelMyOrder(createdOrder.getOrderCode(), "Đổi size");
        assertEquals("CANCELLED", cancelledOrder.getStatus());

        ProductVariant afterCancel = productVariantRepository.findById(variantId).orElseThrow();
        assertEquals(initialStock, afterCancel.getStock());

        // 5. Admin login & Stock Import -> verify stock increased
        AuthDtos.AuthResponse adminAuth = authService.login(
                new AuthDtos.LoginRequest("admin@luxe.vn", "admin123")
        );
        assertTrue(adminAuth.getUser().isAdmin());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@luxe.vn", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        AdminDtos.StockImportResponseDto stockImport = stockImportService.createStockImport(
                new AdminDtos.CreateStockImportRequest(
                        "Xưởng May Tân Bình",
                        "Nhập bổ sung",
                        List.of(new AdminDtos.StockImportItemRequest(variantId, 15, new BigDecimal("550000")))
                )
        );
        assertNotNull(stockImport.getImportCode());

        ProductVariant afterImport = productVariantRepository.findById(variantId).orElseThrow();
        assertEquals(initialStock + 15, afterImport.getStock());

        // 5b. Verify slug-only public product route & Admin updates an ordered & stock-imported product in-place
        assertNotNull(products.get(0).getSlug());
        CatalogDtos.ProductResponseDto publicProdBySlug = catalogService.getProductBySlug(products.get(0).getSlug());
        assertEquals(products.get(0).getId(), publicProdBySlug.getId());
        assertTrue(publicProdBySlug.getAdminVariants().isEmpty(), "Public product detail must not expose adminVariants");
        assertEquals(null, publicProdBySlug.getProductColors().get(0).getVariants().get(0).getCostPrice(),
                "Public product detail must hide internal variant costPrice");
        assertEquals(null, createdOrder.getItems().get(0).getCostPrice(),
                "Customer order response must hide internal item costPrice");
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () -> catalogService.getProductBySlug(String.valueOf(products.get(0).getId())));
        assertEquals(ErrorCode.INVALID_PRODUCT_SLUG, ex.getErrorCode());

        CatalogDtos.ProductResponseDto existingProd = adminManagementService.getProductById(products.get(0).getId());
        CatalogDtos.AdminProductUpsertRequest updateReq = new CatalogDtos.AdminProductUpsertRequest(
                existingProd.getName(),
                existingProd.getDescription(),
                existingProd.getBasePrice(),
                existingProd.getDiscountPercent(),
                existingProd.isNew(),
                existingProd.isBestSeller(),
                existingProd.getSku(),
                existingProd.getTotalStock(),
                existingProd.getCategory().getSlug(),
                existingProd.getBrand(),
                existingProd.getImages(),
                existingProd.getOptions(),
                existingProd.getAdminVariants(),
                "published"
        );
        CatalogDtos.ProductResponseDto updatedProd = adminManagementService.updateAdminProduct(existingProd.getId(), updateReq);
        assertEquals(existingProd.getId(), updatedProd.getId());
        assertEquals(initialStock + 15, productVariantRepository.findById(variantId).orElseThrow().getStock());

        // 5c. Verify Draft product creation, Vietnamese SKU sanitization, 1-step initial stock import & safe partial update
        CatalogDtos.AdminProductUpsertRequest draftReq = CatalogDtos.AdminProductUpsertRequest.builder()
                .name("Áo Khoác Nháp Thu Đông")
                .price(BigDecimal.ZERO)
                .category(existingProd.getCategory().getSlug())
                .status("draft")
                .build();
        CatalogDtos.ProductResponseDto savedDraft = adminManagementService.createAdminProduct(draftReq);
        assertFalse(savedDraft.isActive());
        assertTrue(savedDraft.getOptions().isEmpty(), "Draft placeholder should not leak dummy options");

        CatalogDtos.AdminVariantPayloadDto vBlackS = CatalogDtos.AdminVariantPayloadDto.builder()
                .sku("41M8939-Đen-S")
                .price(new BigDecimal("1432000"))
                .costPrice(new BigDecimal("700000"))
                .stock(12)
                .options(java.util.Map.of("Màu sắc", "Đen", "Kích thước", "S"))
                .build();
        CatalogDtos.AdminVariantPayloadDto vBlackM = CatalogDtos.AdminVariantPayloadDto.builder()
                .sku("41M8939-Đen-M")
                .price(new BigDecimal("1432000"))
                .costPrice(new BigDecimal("700000"))
                .stock(8)
                .options(java.util.Map.of("Màu sắc", "Đen", "Kích thước", "M"))
                .build();

        CatalogDtos.AdminProductUpsertRequest newProdReq = CatalogDtos.AdminProductUpsertRequest.builder()
                .name("Đầm A Xếp Ly Rose Cobalt Mới")
                .sku("41M8939")
                .price(new BigDecimal("1432000"))
                .material("Vải Tuytsi cao cấp")
                .careInstructions("Giặt tay nhẹ nhàng")
                .category(existingProd.getCategory().getSlug())
                .colorImages(java.util.Map.of("Đen", List.of("/uploads/test-black.jpg")))
                .variants(List.of(vBlackS, vBlackM))
                .status("published")
                .build();
        CatalogDtos.ProductResponseDto createdNewProd = adminManagementService.createAdminProduct(newProdReq);
        assertEquals("41M8939", createdNewProd.getSku());
        assertEquals(20, createdNewProd.getTotalStock(), "1-step initial stock should create StockImport and populate stock");
        assertTrue(createdNewProd.getAdminVariants().get(0).getSku().matches("^[A-Za-z0-9_-]+$"));

        // Toggling status without sending material/careInstructions must preserve them
        CatalogDtos.AdminProductUpsertRequest toggleHideReq = CatalogDtos.AdminProductUpsertRequest.builder()
                .name(createdNewProd.getName())
                .price(createdNewProd.getBasePrice())
                .sku(createdNewProd.getSku())
                .category(createdNewProd.getCategory().getSlug())
                .status("draft")
                .build();
        CatalogDtos.ProductResponseDto hiddenProd = adminManagementService.updateAdminProduct(createdNewProd.getId(), toggleHideReq);
        assertFalse(hiddenProd.isActive());
        assertEquals("Vải Tuytsi cao cấp", hiddenProd.getMaterial());
        assertEquals("Giặt tay nhẹ nhàng", hiddenProd.getCareInstructions());

        // 6. Dashboard analytics returns positive revenue & chart data
        AdminDtos.DashboardResponseDto dashboard = analyticsService.getDashboardAndReports();
        assertTrue(dashboard.getStats().getTotalRevenue().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(6, dashboard.getChartData().size());

        SecurityContextHolder.clearContext();
    }

    @Test
    void reviewOnlyAllowedAfterProductPurchasedAndCompleted() {
        List<CatalogDtos.ProductResponseDto> products = catalogService.filterPublicProducts(
                null, null, null, null, null, null, null, null, null, null
        );
        Long productId = products.get(1).getId();

        // 1. Unauthenticated -> NOT_LOGGED_IN
        SecurityContextHolder.clearContext();
        CatalogDtos.ReviewEligibilityDto unauthEligible = catalogService.getReviewEligibility(productId);
        assertFalse(unauthEligible.isCanReview());
        assertEquals("NOT_LOGGED_IN", unauthEligible.getReason());

        // 2. Customer login who hasn't purchased product -> NOT_PURCHASED
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "khachhang@gmail.com", null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );
        CatalogDtos.ReviewEligibilityDto notPurchasedEligible = catalogService.getReviewEligibility(productId);
        assertFalse(notPurchasedEligible.isCanReview());
        assertEquals("NOT_PURCHASED", notPurchasedEligible.getReason());

        BusinessException notPurchasedEx = assertThrows(
                BusinessException.class,
                () -> catalogService.addProductReview(productId, new CatalogDtos.CreateReviewRequest(5, "Rất đẹp"))
        );
        assertEquals(ErrorCode.REVIEW_PURCHASE_REQUIRED, notPurchasedEx.getErrorCode());

        // 3. Customer places order for product 1's variant
        Long variantId = products.get(1).getProductColors().get(0).getVariants().get(0).getId();
        OrderDtos.CreateOrderRequest orderReq = new OrderDtos.CreateOrderRequest(
                "Nguyễn Minh Anh",
                "0901234567",
                "khachhang@gmail.com",
                "68 Nguyễn Huệ, Quận 1, TP.HCM",
                "COD",
                null,
                "Giao nhanh",
                List.of(new OrderDtos.CreateOrderItemRequest(variantId, 1))
        );
        OrderDtos.OrderResponseDto order = orderService.createOrder(orderReq);

        // While order is PENDING, review is still NOT allowed
        CatalogDtos.ReviewEligibilityDto pendingEligible = catalogService.getReviewEligibility(productId);
        assertFalse(pendingEligible.isCanReview());
        assertEquals("NOT_PURCHASED", pendingEligible.getReason());

        // 4. Admin transitions order to PROCESSING -> SHIPPING -> COMPLETED
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@luxe.vn", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );
        orderService.updateAdminOrderStatus(order.getOrderCode(), new OrderDtos.UpdateOrderStatusRequest("PROCESSING", null));
        orderService.updateAdminOrderStatus(order.getOrderCode(), new OrderDtos.UpdateOrderStatusRequest("SHIPPING", null));
        orderService.updateAdminOrderStatus(order.getOrderCode(), new OrderDtos.UpdateOrderStatusRequest("COMPLETED", null));

        // 5. Customer now eligible to review
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "khachhang@gmail.com", null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );
        CatalogDtos.ReviewEligibilityDto eligible = catalogService.getReviewEligibility(productId);
        assertTrue(eligible.isCanReview());
        assertTrue(eligible.isPurchased());
        assertFalse(eligible.isReviewed());

        // Review succeeds
        CatalogDtos.ReviewDto review = catalogService.addProductReview(
                productId,
                new CatalogDtos.CreateReviewRequest(5, "Chất vải tuyệt vời, mặc rất vừa vặn!")
        );
        assertNotNull(review.getId());
        assertEquals(5, review.getRating());

        // 6. Cannot review again -> ALREADY_REVIEWED
        CatalogDtos.ReviewEligibilityDto alreadyEligible = catalogService.getReviewEligibility(productId);
        assertFalse(alreadyEligible.isCanReview());
        assertTrue(alreadyEligible.isReviewed());
        assertEquals("ALREADY_REVIEWED", alreadyEligible.getReason());

        BusinessException alreadyEx = assertThrows(
                BusinessException.class,
                () -> catalogService.addProductReview(productId, new CatalogDtos.CreateReviewRequest(4, "Đánh giá lần 2"))
        );
        assertEquals(ErrorCode.REVIEW_ALREADY_EXISTS, alreadyEx.getErrorCode());

        SecurityContextHolder.clearContext();
    }
}

