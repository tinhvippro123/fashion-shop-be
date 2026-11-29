package com.fashionshop.be;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionshop.be.security.OtpPurpose;
import com.fashionshop.be.security.OtpService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full-Stack HTTP Contract & End-to-End Integration Test:
 * Simulates Next.js Frontend (Origin: http://localhost:3000, HttpOnly Cookie auth, JSON payloads)
 * calling all 11 REST Controllers through Spring Security, CORS, Bean Validation, and JPA/H2.
 */
@SpringBootTest
@ActiveProfiles("test")
class FullHttpApiContractTest {

    private static final String FE_ORIGIN = "http://localhost:3000";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private OtpService otpService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUpMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private Cookie loginAndExtractCookie(String email, String password) throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", FE_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FE_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").doesNotExist())
                .andReturn();

        Cookie cookie = loginRes.getResponse().getCookie("access_token");
        assertNotNull(cookie, "Login must issue HttpOnly access_token cookie");
        assertTrue(cookie.isHttpOnly(), "access_token cookie must be HttpOnly");
        assertFalse(cookie.getValue().isBlank());
        return cookie;
    }

    @Test
    void corsPreflightPublicCatalogBannersAndAuthOtpRegisterLogoutFlowMustWorkEndToEnd() throws Exception {
        // 1. CORS Preflight from Next.js Frontend (http://localhost:3000)
        mockMvc.perform(options("/api/orders")
                        .header("Origin", FE_ORIGIN)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FE_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        // 2. Health & Public Banners
        mockMvc.perform(get("/api/health").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/banners").param("position", "HERO").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(2));

        // 3. Public Catalog: categories tree, colors, sizes, products, detail, active vouchers
        MvcResult categoriesRes = mockMvc.perform(get("/api/catalog/categories").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andReturn();

        mockMvc.perform(get("/api/catalog/colors").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(get("/api/catalog/sizes").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        MvcResult allProductsRes = mockMvc.perform(get("/api/catalog/products").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode allProductsArr = objectMapper.readTree(allProductsRes.getResponse().getContentAsString()).path("data");
        int totalPublicProducts = allProductsArr.size();

        MvcResult productsRes = mockMvc.perform(get("/api/catalog/products")
                        .param("categorySlug", "nu")
                        .header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        JsonNode productsData = objectMapper.readTree(productsRes.getResponse().getContentAsString()).path("data");
        String categoriesJson = categoriesRes.getResponse().getContentAsString();
        assertTrue(productsData.isArray() && !productsData.isEmpty(),
                "Category 'nu' subtree must return products; totalPublicProducts=" + totalPublicProducts
                        + ", sampleCat=" + (allProductsArr.isEmpty() ? "NONE" : allProductsArr.get(0).path("category"))
                        + ", categories=" + categoriesJson);
        assertTrue(productsData.size() < totalPublicProducts, "categorySlug=nu filter must narrow results below full catalog");

        MvcResult nuNewRes = mockMvc.perform(get("/api/catalog/products")
                        .param("categorySlug", "hang-nu-moi-ve")
                        .header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode nuNewData = objectMapper.readTree(nuNewRes.getResponse().getContentAsString()).path("data");
        assertTrue(nuNewData.isArray() && !nuNewData.isEmpty(),
                "3-level Category.belongsToRoot('nu') must return products for 'hang-nu-moi-ve'");

        mockMvc.perform(get("/api/catalog/products").param("categorySlug", "nam").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/catalog/products").param("hotDeals", "true").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/catalog/products").param("keyword", "Áo").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        String firstSlug = productsData.get(0).path("slug").asText();
        assertNull(productsData.get(0).path("productColors").get(0).path("variants").get(0).get("costPrice") == null
                || productsData.get(0).path("productColors").get(0).path("variants").get(0).path("costPrice").isNull()
                ? null : "leaked", "Storefront JSON must not leak costPrice");

        mockMvc.perform(get("/api/catalog/products/{slug}", firstSlug).header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value(firstSlug));

        mockMvc.perform(get("/api/catalog/vouchers/active").header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        // 4. Send OTP HTTP endpoint + Cooldown protection
        mockMvc.perform(post("/api/auth/send-otp")
                        .header("Origin", FE_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cooldown-test@luxe.vn\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("cooldown-test@luxe.vn"));

        mockMvc.perform(post("/api/auth/send-otp")
                        .header("Origin", FE_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cooldown-test@luxe.vn\"}"))
                .andExpect(status().isBadRequest());

        // 5. Register with NFD Vietnamese Name + 3-level VN Address -> Cookie Auth -> /me -> Forgot Password -> Logout
        String regEmail = "nfd.student@luxe.vn";
        String otp = otpService.issueOtp(OtpPurpose.REGISTER, regEmail);
        String nfdFullName = Normalizer.normalize("Nguyễn Ngọc Hoàng Huyền Trang", Normalizer.Form.NFD);

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .header("Origin", FE_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("fullName", "  " + nfdFullName + "  "),
                                Map.entry("email", regEmail),
                                Map.entry("phone", "0938112233"),
                                Map.entry("gender", "FEMALE"),
                                Map.entry("dateOfBirth", "2003-09-15"),
                                Map.entry("otpCode", otp),
                                Map.entry("password", "MatKhau@123"),
                                Map.entry("province", "Thành phố Hồ Chí Minh"),
                                Map.entry("district", "Quận 1"),
                                Map.entry("ward", "Phường Bến Nghé"),
                                Map.entry("streetAddress", "123 Lê Lợi")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.fullName").value("Nguyễn Ngọc Hoàng Huyền Trang"))
                .andReturn();

        Cookie regCookie = regRes.getResponse().getCookie("access_token");
        assertNotNull(regCookie);

        mockMvc.perform(get("/api/auth/me").cookie(regCookie).header("Origin", FE_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(regEmail))
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Ngọc Hoàng Huyền Trang"));

        // Forgot password flow
        String resetOtp = otpService.issueOtp(OtpPurpose.FORGOT_PASSWORD, regEmail);
        mockMvc.perform(post("/api/auth/forgot-password/reset")
                        .header("Origin", FE_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", regEmail,
                                "otpCode", resetOtp,
                                "newPassword", "MatKhauMoi@456"
                        ))))
                .andExpect(status().isOk());

        // Login with new password succeeds
        Cookie reLoginCookie = loginAndExtractCookie(regEmail, "MatKhauMoi@456");
        assertNotNull(reLoginCookie);

        // Logout clears cookie
        MvcResult logoutRes = mockMvc.perform(post("/api/auth/logout").cookie(reLoginCookie))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cleared = logoutRes.getResponse().getCookie("access_token");
        assertNotNull(cleared);
        assertEquals(0, cleared.getMaxAge());
    }

    @Test
    void customerCartCheckoutVnPayOrderLifecycleVerifiedReviewAndAdminCrudMustWorkEndToEnd() throws Exception {
        Cookie customerCookie = loginAndExtractCookie("tranthibao@gmail.com", "123456");
        Cookie adminCookie = loginAndExtractCookie("admin@luxe.vn", "admin123");

        // 1. Role Security Boundary: Customer cannot access /api/admin/**, Anonymous cannot access /api/account/**
        mockMvc.perform(get("/api/admin/dashboard").cookie(customerCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/account/profile"))
                .andExpect(status().isForbidden());

        // 2. Vietnamese Validation Negative HTTP 400 Checks (matching FE api.ts field error extraction)
        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "H'Hen Niê",
                                "email", "hhen@luxe.vn",
                                "phone", "0123456789", // invalid VN prefix 01
                                "subject", "Hỗ trợ đơn hàng",
                                "message", "Nội dung liên hệ hợp lệ trên 10 ký tự."
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.phone").exists());

        mockMvc.perform(post("/api/cart/sync")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"variantId\":1,\"quantity\":51}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // 3. Account Profile, Address Book & Wishlist
        mockMvc.perform(put("/api/account/profile")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Trần Thị Bảo Ngọc",
                                "phone", "0912345678",
                                "gender", "FEMALE",
                                "dateOfBirth", "1998-11-02"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Trần Thị Bảo Ngọc"));

        MvcResult addAddrRes = mockMvc.perform(post("/api/account/addresses")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientName", "H'Hen Niê",
                                "phone", "0977889900",
                                "province", "Thành phố Đà Nẵng",
                                "district", "Quận Hải Châu",
                                "ward", "Phường Hải Châu I",
                                "streetAddress", "88 Bạch Đằng",
                                "isDefault", false
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recipientName").value("H'Hen Niê"))
                .andReturn();
        long newAddrId = objectMapper.readTree(addAddrRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(delete("/api/account/addresses/{id}", newAddrId).cookie(customerCookie))
                .andExpect(status().isOk());

        // Find an in-stock variant for full Cart -> Voucher -> Checkout -> VNPay -> Admin Complete -> Review flow
        MvcResult variantsRes = mockMvc.perform(get("/api/admin/variants").cookie(adminCookie))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode variants = objectMapper.readTree(variantsRes.getResponse().getContentAsString()).path("data");
        JsonNode chosenVariant = null;
        for (JsonNode v : variants) {
            if (v.path("stock").asInt() >= 5 && v.path("price").asDouble() >= 300000) {
                chosenVariant = v;
                break;
            }
        }
        assertNotNull(chosenVariant, "Seeded catalog must contain an in-stock variant >= 300.000đ");
        long variantId = chosenVariant.path("id").asLong();
        long productId = chosenVariant.path("productId").asLong();

        // Wishlist toggle
        mockMvc.perform(post("/api/account/wishlists/{productId}", productId).cookie(customerCookie))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/account/wishlists").cookie(customerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        // 4. Cart Add -> Update -> Sync
        MvcResult cartAddRes = mockMvc.perform(post("/api/cart/items")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "variantId", variantId,
                                "quantity", 2
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andReturn();
        long cartItemId = objectMapper.readTree(cartAddRes.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(put("/api/cart/items/{id}", cartItemId)
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(1));

        // 5. Validate Voucher WELCOME50 -> Place VNPay Order -> Direct-Pay NCB -> Track Order
        mockMvc.perform(post("/api/catalog/vouchers/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "WELCOME50",
                                "subtotal", 600000
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.discountAmount").value(50000));

        MvcResult orderRes = mockMvc.perform(post("/api/orders")
                        .cookie(customerCookie)
                        .header("Origin", FE_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientName", "Trần Thị Bảo Ngọc",
                                "recipientPhone", "0912345678",
                                "shippingAddress", "25 Tràng Tiền, Phường Tràng Tiền, Quận Hoàn Kiếm, Thành phố Hà Nội",
                                "paymentMethod", "VNPAY",
                                "voucherCode", "WELCOME50",
                                "note", "Giao giờ hành chính giúp mình",
                                "items", java.util.List.of(Map.of("variantId", variantId, "quantity", 1))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").exists())
                .andExpect(jsonPath("$.data.paymentUrl").exists())
                .andReturn();
        String orderCode = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .path("data").path("orderCode").asText();

        // Direct Pay (NCB in-app modal flow)
        mockMvc.perform(post("/api/payment/direct-pay")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderCode", orderCode,
                                "bankCode", "NCB",
                                "phone", "0912345678"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));

        // Public Order Tracking with matching phone succeeds; wrong phone fails
        mockMvc.perform(get("/api/orders/track")
                        .param("orderCode", orderCode)
                        .param("phone", "0912345678"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value(orderCode))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));

        mockMvc.perform(get("/api/orders/track")
                        .param("orderCode", orderCode)
                        .param("phone", "0999999999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ORDER_PHONE_MISMATCH"));

        // Customer order history, single order lookup, COD order cancel & forged VNPay callback rejection
        mockMvc.perform(get("/api/orders/my-orders").cookie(customerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/orders/{code}", orderCode).cookie(customerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value(orderCode));

        MvcResult codOrderRes = mockMvc.perform(post("/api/orders")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientName", "Trần Thị Bảo Ngọc",
                                "recipientPhone", "0912345678",
                                "shippingAddress", "25 Tràng Tiền, Phường Tràng Tiền, Quận Hoàn Kiếm, Thành phố Hà Nội",
                                "paymentMethod", "COD",
                                "items", java.util.List.of(Map.of("variantId", variantId, "quantity", 1))
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String codOrderCode = objectMapper.readTree(codOrderRes.getResponse().getContentAsString())
                .path("data").path("orderCode").asText();
        mockMvc.perform(put("/api/orders/{code}/cancel", codOrderCode)
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Đổi ý chọn màu khác\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        mockMvc.perform(get("/api/payment/vnpay/callback")
                        .param("vnp_TxnRef", orderCode)
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_SecureHash", "deadbeef"))
                .andExpect(status().isBadRequest());

        // Account password change & restore
        mockMvc.perform(put("/api/account/password")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"123456\",\"newPassword\":\"Moi123456\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/account/password")
                        .cookie(customerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Moi123456\",\"newPassword\":\"123456\"}"))
                .andExpect(status().isOk());

        // 6. Admin Order Lifecycle Transition -> Notification Observer -> Customer Verified Review -> Admin Moderation
        mockMvc.perform(get("/api/admin/orders").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/admin/orders/{code}", orderCode).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value(orderCode))
                .andExpect(jsonPath("$.data.status").value("PROCESSING"));

        // State Pattern guard: transitioning PROCESSING -> PROCESSING must be rejected with 400
        mockMvc.perform(put("/api/admin/orders/{code}/status", orderCode)
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isBadRequest());

        for (String nextStatus : java.util.List.of("SHIPPING", "COMPLETED")) {
            mockMvc.perform(put("/api/admin/orders/{code}/status", orderCode)
                            .cookie(adminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("status", nextStatus))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value(nextStatus));
        }

        // Customer receives notification, reads single notification & marks all read
        mockMvc.perform(get("/api/notifications/unread-count").cookie(customerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").isNumber());
        MvcResult notifListRes = mockMvc.perform(get("/api/notifications").cookie(customerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andReturn();
        JsonNode notifArr = objectMapper.readTree(notifListRes.getResponse().getContentAsString()).path("data");
        if (!notifArr.isEmpty()) {
            long firstNotifId = notifArr.get(0).path("id").asLong();
            mockMvc.perform(put("/api/notifications/{id}/read", firstNotifId).cookie(customerCookie))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(put("/api/notifications/mark-read").cookie(customerCookie))
                .andExpect(status().isOk());

        // Customer reviews product if not yet reviewed, or verifies eligibility endpoint
        MvcResult eligRes = mockMvc.perform(get("/api/catalog/products/{id}/review-eligibility", productId)
                        .cookie(customerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purchased").value(true))
                .andReturn();
        boolean alreadyReviewed = objectMapper.readTree(eligRes.getResponse().getContentAsString())
                .path("data").path("reviewed").asBoolean();
        mockMvc.perform(get("/api/catalog/products/{id}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/admin/reviews").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        if (!alreadyReviewed) {
            MvcResult revRes = mockMvc.perform(post("/api/catalog/products/{id}/reviews", productId)
                            .cookie(customerCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "rating", 5,
                                    "comment", "Sản phẩm chuẩn form dáng Việt Nam, đường may rất đẹp!"
                            ))))
                    .andExpect(status().isOk())
                    .andReturn();
            String reviewId = objectMapper.readTree(revRes.getResponse().getContentAsString())
                    .path("data").path("id").asText();

            mockMvc.perform(put("/api/admin/reviews/{id}/reply", reviewId)
                            .cookie(adminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reply\":\"Cảm ơn bạn đã tin chọn LUXE Fashion!\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.reply").value("Cảm ơn bạn đã tin chọn LUXE Fashion!"));

            mockMvc.perform(put("/api/admin/reviews/{id}/visibility", reviewId).cookie(adminCookie))
                    .andExpect(status().isOk());

            mockMvc.perform(delete("/api/admin/reviews/{id}", reviewId).cookie(adminCookie))
                    .andExpect(status().isOk());
        }

        // 7. Admin Modules: Dashboard, Categories, Colors, FREE SIZE, Banners, Stock Import, Vouchers, Contacts, Customers
        mockMvc.perform(get("/api/admin/dashboard").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stats.totalRevenue").exists());

        // Category CRUD
        MvcResult catCreate = mockMvc.perform(post("/api/admin/categories")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Áo sơ mi - Áo kiểu Test\",\"slug\":\"ao-so-mi-ao-kieu-test\",\"isActive\":true}"))
                .andExpect(status().isOk())
                .andReturn();
        long catId = objectMapper.readTree(catCreate.getResponse().getContentAsString()).path("data").path("numericId").asLong();
        mockMvc.perform(delete("/api/admin/categories/{id}", catId).cookie(adminCookie))
                .andExpect(status().isOk());

        // Color negative ("12345") & positive ("Đỏ Đô Test")
        mockMvc.perform(post("/api/admin/colors")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"12345\",\"hexCode\":\"#111111\"}"))
                .andExpect(status().isBadRequest());

        MvcResult colorCreate = mockMvc.perform(post("/api/admin/colors")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Đỏ Đô Test\",\"hexCode\":\"#800020\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long colorId = objectMapper.readTree(colorCreate.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(delete("/api/admin/colors/{id}", colorId).cookie(adminCookie))
                .andExpect(status().isOk());

        // Size "FREE SIZE" with single space
        MvcResult sizeCreate = mockMvc.perform(post("/api/admin/sizes")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"FREE SIZE\",\"sortOrder\":99}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("FREE SIZE"))
                .andReturn();
        long sizeId = objectMapper.readTree(sizeCreate.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(delete("/api/admin/sizes/{id}", sizeId).cookie(adminCookie))
                .andExpect(status().isOk());

        // Banner unsafe URL rejected, safe URL accepted
        mockMvc.perform(post("/api/admin/banners")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Banner xấu\",\"imageUrl\":\"javascript:alert(1)\",\"position\":\"HERO\",\"sortOrder\":5}"))
                .andExpect(status().isBadRequest());

        MvcResult bannerCreate = mockMvc.perform(post("/api/admin/banners")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Banner Thu Đông\",\"imageUrl\":\"/client/img/banner-1.jpg\",\"targetUrl\":\"/danh-muc/nu\",\"position\":\"HERO\",\"sortOrder\":10,\"isActive\":true}"))
                .andExpect(status().isOk())
                .andReturn();
        long bannerId = objectMapper.readTree(bannerCreate.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(patch("/api/admin/banners/{id}/status", bannerId).cookie(adminCookie))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/banners/{id}", bannerId).cookie(adminCookie))
                .andExpect(status().isOk());

        // Stock Import: fractional VNĐ rejected, integer VNĐ accepted
        mockMvc.perform(post("/api/admin/stock-imports")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplierName\":\"Xưởng May Test\",\"items\":[{\"variantId\":" + variantId + ",\"quantity\":5,\"unitCost\":150000.5}]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/admin/stock-imports")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplierName\":\"Xưởng May Test\",\"note\":\"Nhập thử E2E\",\"items\":[{\"variantId\":" + variantId + ",\"quantity\":5,\"unitCost\":250000}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalQuantity").value(5));

        MvcResult importsList = mockMvc.perform(get("/api/admin/stock-imports").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andReturn();
        long firstImportId = objectMapper.readTree(importsList.getResponse().getContentAsString())
                .path("data").get(0).path("id").asLong();
        mockMvc.perform(get("/api/admin/stock-imports/{id}", firstImportId).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(firstImportId));

        // Admin Product CRUD + Option Suggestions (matching FE ProductForm payload)
        mockMvc.perform(get("/api/admin/options/suggestions").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.names").isArray());

        // Domain Aggregate Guard: publishing without color images must return 400 PRODUCT_IMAGES_REQUIRED
        mockMvc.perform(post("/api/admin/products")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Đầm Lụa Thiếu Ảnh",
                                "price", 890000,
                                "stock", 5,
                                "category", "nu",
                                "status", "published"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PRODUCT_IMAGES_REQUIRED"));

        MvcResult prodCreate = mockMvc.perform(post("/api/admin/products")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("name", "Đầm Lụa E2E Test"),
                                Map.entry("description", "Thiết kế lụa cao cấp kiểm thử E2E"),
                                Map.entry("material", "Lụa tơ tằm 100%"),
                                Map.entry("careInstructions", "Giặt tay nhẹ với nước lạnh"),
                                Map.entry("price", 890000),
                                Map.entry("discountPercent", 10),
                                Map.entry("isNew", true),
                                Map.entry("isBestSeller", false),
                                Map.entry("sku", "DAM-E2E-01"),
                                Map.entry("stock", 10),
                                Map.entry("category", "nu"),
                                Map.entry("brand", "LUXE"),
                                Map.entry("status", "published"),
                                Map.entry("colorImages", Map.of("Đen", java.util.List.of("/client/img/product-1.jpg"))),
                                Map.entry("options", java.util.List.of(
                                        Map.of("name", "Màu sắc", "values", java.util.List.of("Đen")),
                                        Map.of("name", "Kích thước", "values", java.util.List.of("M"))
                                )),
                                Map.entry("variants", java.util.List.of(
                                        Map.of(
                                                "sku", "DAM-E2E-01-DEN-M",
                                                "price", 890000,
                                                "costPrice", 450000,
                                                "stock", 10,
                                                "options", Map.of("Màu sắc", "Đen", "Kích thước", "M")
                                        )
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Đầm Lụa E2E Test"))
                .andReturn();
        long createdProdId = objectMapper.readTree(prodCreate.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/admin/products/{id}", createdProdId).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(createdProdId));

        mockMvc.perform(put("/api/admin/products/{id}", createdProdId)
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Đầm Lụa E2E Test Updated",
                                "price", 890000,
                                "discountPercent", 15,
                                "sku", "DAM-E2E-01",
                                "stock", 10,
                                "category", "nu",
                                "brand", "LUXE",
                                "status", "draft"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Đầm Lụa E2E Test Updated"));

        mockMvc.perform(delete("/api/admin/products/{id}", createdProdId).cookie(adminCookie))
                .andExpect(status().isOk());

        // Voucher: odd minOrderValue (500đ) rejected, valid voucher accepted & lifecycle actions work
        String startStr = LocalDateTime.now().plusDays(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        String endStr = LocalDateTime.now().plusDays(10).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        mockMvc.perform(post("/api/admin/vouchers")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BAD500\",\"discountType\":\"FIXED_AMOUNT\",\"discountValue\":50000,\"minOrderValue\":500,\"startDate\":\"" + startStr + "\",\"endDate\":\"" + endStr + "\",\"usageLimit\":10}"))
                .andExpect(status().isBadRequest());

        MvcResult voucherCreate = mockMvc.perform(post("/api/admin/vouchers")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"E2ETEST50\",\"name\":\"Test E2E\",\"discountType\":\"FIXED_AMOUNT\",\"discountValue\":50000,\"minOrderValue\":300000,\"startDate\":\"" + startStr + "\",\"endDate\":\"" + endStr + "\",\"usageLimit\":20}"))
                .andExpect(status().isOk())
                .andReturn();
        long voucherId = objectMapper.readTree(voucherCreate.getResponse().getContentAsString()).path("data").path("numericId").asLong();
        mockMvc.perform(put("/api/admin/vouchers/{id}/action", voucherId)
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"CANCEL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rawStatus").value("CANCELLED"));

        // Public Contact Submit -> Admin Reply -> Admin Delete
        MvcResult contactCreate = mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "H'Hen Niê",
                                "email", "hhen@example.com",
                                "phone", "0938999888",
                                "subject", "Tư vấn chọn size",
                                "message", "Mình cao 1m72 nặng 54kg mặc đầm size M hay L vừa ạ?"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long contactId = objectMapper.readTree(contactCreate.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/admin/contacts/{id}/reply", contactId)
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reply\":\"Dạ chị mặc size M sẽ ôm dáng chuẩn đẹp nhất ạ!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REPLIED"));

        mockMvc.perform(delete("/api/admin/contacts/{id}", contactId).cookie(adminCookie))
                .andExpect(status().isOk());

        // Admin Customers list, detail & status toggle
        MvcResult custListRes = mockMvc.perform(get("/api/admin/customers").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andReturn();
        JsonNode customers = objectMapper.readTree(custListRes.getResponse().getContentAsString()).path("data");
        assertFalse(customers.isEmpty());
        String firstCustomerId = customers.get(0).path("id").asText();

        mockMvc.perform(get("/api/admin/customers/{id}", firstCustomerId).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(firstCustomerId));

        mockMvc.perform(put("/api/admin/customers/{id}/status", firstCustomerId)
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("BANNED"));

        mockMvc.perform(put("/api/admin/customers/{id}/status", firstCustomerId)
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));
    }
}
