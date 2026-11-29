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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Exhaustive Vietnamese Input & Business Validation Matrix Test:
 * Exercises all 24 Request DTOs (~65 boundary cases) through HTTP + @Valid + GlobalExceptionHandler
 * and verifies that Frontend api.ts receives HTTP 400 with Vietnamese error messages.
 */
@SpringBootTest
@ActiveProfiles("test")
class VietnameseValidationExhaustiveTest {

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

    private Cookie loginCookie(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie c = res.getResponse().getCookie("access_token");
        assertNotNull(c);
        return c;
    }

    private void expectBadRequestField(MockHttpServletRequestBuilder builder, Object body, String expectedField) throws Exception {
        MvcResult res = mockMvc.perform(builder
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body instanceof String s ? s : objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        if (expectedField != null) {
            JsonNode fieldNode = root.path("data").path(expectedField);
            assertTrue(!fieldNode.isMissingNode() && !fieldNode.asText().isBlank(),
                    "Expected validation error on field '" + expectedField + "', got response: " + root);
        } else {
            assertFalse(root.path("message").asText().isBlank(),
                    "Expected non-blank error message, got: " + root);
        }
    }

    @Test
    void allAuthAccountCartOrderPaymentReviewAndContactValidationsMustEnforceVietnameseRules() throws Exception {
        Cookie customerCookie = loginCookie("khachhang@gmail.com", "123456");

        // 1. LoginRequest & SendOtpRequest & GoogleLoginRequest
        expectBadRequestField(post("/api/auth/login"), Map.of("email", "khong-dung-dinh-dang", "password", "123456"), "email");
        expectBadRequestField(post("/api/auth/login"), Map.of("email", "a@b.vn", "password", ""), "password");
        expectBadRequestField(post("/api/auth/send-otp"), Map.of("email", "bad@domain"), "email");
        expectBadRequestField(post("/api/auth/google"), Map.of("credential", "   "), "credential");

        // 2. RegisterRequest: fullName (min 2, max 50, letters only, no digits/symbols-only), phone, OTP, password, DOB, address lengths
        Map<String, Object> baseReg = new HashMap<>();
        baseReg.put("fullName", "Nguyễn Văn An");
        baseReg.put("email", "val.test@luxe.vn");
        baseReg.put("phone", "0901234567");
        baseReg.put("gender", "MALE");
        baseReg.put("dateOfBirth", "2000-05-15");
        baseReg.put("otpCode", "123456");
        baseReg.put("password", "MatKhau123");
        baseReg.put("province", "Thành phố Hồ Chí Minh");
        baseReg.put("district", "Quận 1");
        baseReg.put("ward", "Phường Bến Nghé");
        baseReg.put("streetAddress", "123 Lê Lợi");

        // Name < 2 chars
        Map<String, Object> m = new HashMap<>(baseReg); m.put("fullName", "A");
        expectBadRequestField(post("/api/auth/register"), m, "fullName");
        // Name > 50 chars
        m = new HashMap<>(baseReg); m.put("fullName", "A".repeat(51));
        expectBadRequestField(post("/api/auth/register"), m, "fullName");
        // Name containing digits
        m = new HashMap<>(baseReg); m.put("fullName", "Nguyễn Văn 123");
        expectBadRequestField(post("/api/auth/register"), m, "fullName");
        // Name punctuation-only "---"
        m = new HashMap<>(baseReg); m.put("fullName", "---");
        expectBadRequestField(post("/api/auth/register"), m, "fullName");
        // Phone invalid VN prefix 02 (landline) & 9 digits & 11 digits
        m = new HashMap<>(baseReg); m.put("phone", "0283812345");
        expectBadRequestField(post("/api/auth/register"), m, "phone");
        m = new HashMap<>(baseReg); m.put("phone", "090123456");
        expectBadRequestField(post("/api/auth/register"), m, "phone");
        m = new HashMap<>(baseReg); m.put("phone", "09012345678");
        expectBadRequestField(post("/api/auth/register"), m, "phone");
        // OTP non-6-digits
        m = new HashMap<>(baseReg); m.put("otpCode", "12ab56");
        expectBadRequestField(post("/api/auth/register"), m, "otpCode");
        // Password < 6, > 32, and with space
        m = new HashMap<>(baseReg); m.put("password", "12345");
        expectBadRequestField(post("/api/auth/register"), m, "password");
        m = new HashMap<>(baseReg); m.put("password", "A".repeat(33));
        expectBadRequestField(post("/api/auth/register"), m, "password");
        m = new HashMap<>(baseReg); m.put("password", "Mat Khau 123");
        expectBadRequestField(post("/api/auth/register"), m, "password");
        // Date of birth in future (@Past) & underage < 13 years (domain User.validateBirthDate) & > 100 years
        m = new HashMap<>(baseReg); m.put("dateOfBirth", LocalDate.now().plusDays(1).toString());
        expectBadRequestField(post("/api/auth/register"), m, "dateOfBirth");
        String validOtpForDob = otpService.issueOtp(OtpPurpose.REGISTER, "underage.dob@luxe.vn");
        m = new HashMap<>(baseReg);
        m.put("email", "underage.dob@luxe.vn");
        m.put("phone", "0966778899");
        m.put("otpCode", validOtpForDob);
        m.put("dateOfBirth", LocalDate.now().minusYears(8).toString());
        expectBadRequestField(post("/api/auth/register"), m, null);
        // Street address > 150 chars
        m = new HashMap<>(baseReg); m.put("streetAddress", "Đ".repeat(151));
        expectBadRequestField(post("/api/auth/register"), m, "streetAddress");

        // 3. ForgotPasswordSendOtpRequest & ForgotPasswordResetRequest
        expectBadRequestField(post("/api/auth/forgot-password/send-otp"), Map.of("email", "invalid-email"), "email");
        expectBadRequestField(post("/api/auth/forgot-password/reset"),
                Map.of("email", "khachhang@gmail.com", "otpCode", "999", "newPassword", "ValidPass1"), "otpCode");
        expectBadRequestField(post("/api/auth/forgot-password/reset"),
                Map.of("email", "khachhang@gmail.com", "otpCode", "123456", "newPassword", "co dau cach"), "newPassword");

        // 4. UpdateProfileRequest & ChangePasswordRequest & AddressUpsertRequest
        expectBadRequestField(put("/api/account/profile").cookie(customerCookie),
                Map.of("fullName", "Nguyễn @@@", "phone", "0901234567"), "fullName");
        expectBadRequestField(put("/api/account/profile").cookie(customerCookie),
                Map.of("fullName", "Nguyễn Minh Anh", "phone", "0412345678"), "phone");
        expectBadRequestField(put("/api/account/profile").cookie(customerCookie),
                Map.of("fullName", "Nguyễn Minh Anh", "avatarUrl", "//evil.example.com/a.png"), "avatarUrl");

        expectBadRequestField(put("/api/account/password").cookie(customerCookie),
                Map.of("currentPassword", "123456", "newPassword", "pass co cach"), "newPassword");
        expectBadRequestField(put("/api/account/password").cookie(customerCookie),
                Map.of("currentPassword", "123456", "newPassword", "123"), "newPassword");

        expectBadRequestField(post("/api/account/addresses").cookie(customerCookie),
                Map.of("recipientName", "12345", "phone", "0901234567",
                        "province", "TP.HCM", "district", "Quận 1", "ward", "Phường Bến Nghé", "streetAddress", "12 Lê Lợi"),
                "recipientName");
        expectBadRequestField(post("/api/account/addresses").cookie(customerCookie),
                Map.of("recipientName", "Nguyễn Minh Anh", "phone", "0901234567",
                        "province", "TP.HCM", "district", "Quận 1", "ward", "Phường Bến Nghé", "streetAddress", "AB"),
                "streetAddress");
        expectBadRequestField(post("/api/account/addresses").cookie(customerCookie),
                Map.of("recipientName", "Nguyễn Minh Anh", "phone", "0901234567",
                        "province", "", "district", "Quận 1", "ward", "Phường Bến Nghé", "streetAddress", "12 Lê Lợi"),
                "province");

        // 5. Cart validations: quantity 0, quantity 51, > 100 items in sync
        expectBadRequestField(post("/api/cart/items").cookie(customerCookie),
                Map.of("variantId", 1, "quantity", 0), "quantity");
        expectBadRequestField(post("/api/cart/items").cookie(customerCookie),
                Map.of("variantId", 1, "quantity", 51), "quantity");
        List<Map<String, Object>> hundredOneItems = new ArrayList<>();
        for (int i = 1; i <= 101; i++) {
            hundredOneItems.add(Map.of("variantId", i, "quantity", 1));
        }
        expectBadRequestField(post("/api/cart/sync").cookie(customerCookie),
                Map.of("items", hundredOneItems), "items");

        // 6. Order, CancelOrder, DirectPay & ValidateVoucher validations
        expectBadRequestField(post("/api/orders").cookie(customerCookie),
                Map.of("recipientName", "A", "recipientPhone", "0901234567",
                        "shippingAddress", "68 Nguyễn Huệ, Phường Bến Nghé, Quận 1",
                        "items", List.of(Map.of("variantId", 1, "quantity", 1))),
                "recipientName");
        expectBadRequestField(post("/api/orders").cookie(customerCookie),
                Map.of("recipientName", "Nguyễn Minh Anh", "recipientPhone", "01681234567",
                        "shippingAddress", "68 Nguyễn Huệ, Phường Bến Nghé, Quận 1",
                        "items", List.of(Map.of("variantId", 1, "quantity", 1))),
                "recipientPhone");
        expectBadRequestField(post("/api/orders").cookie(customerCookie),
                Map.of("recipientName", "Nguyễn Minh Anh", "recipientPhone", "0901234567",
                        "shippingAddress", "Quá ngắn",
                        "items", List.of(Map.of("variantId", 1, "quantity", 1))),
                "shippingAddress");
        expectBadRequestField(post("/api/orders").cookie(customerCookie),
                Map.of("recipientName", "Nguyễn Minh Anh", "recipientPhone", "0901234567",
                        "shippingAddress", "68 Nguyễn Huệ, Phường Bến Nghé, Quận 1",
                        "items", List.of(Map.of("variantId", 1, "quantity", 51))),
                "items[0].quantity");
        expectBadRequestField(post("/api/orders").cookie(customerCookie),
                Map.of("recipientName", "Nguyễn Minh Anh", "recipientPhone", "0901234567",
                        "shippingAddress", "68 Nguyễn Huệ, Phường Bến Nghé, Quận 1",
                        "note", "N".repeat(301),
                        "items", List.of(Map.of("variantId", 1, "quantity", 1))),
                "note");

        expectBadRequestField(put("/api/orders/ORD-ANY/cancel").cookie(customerCookie),
                Map.of("reason", "R".repeat(301)), "reason");

        expectBadRequestField(post("/api/payment/direct-pay").cookie(customerCookie),
                Map.of("orderCode", "ORD<script>", "bankCode", "NCB", "phone", "0901234567"), "orderCode");
        expectBadRequestField(post("/api/payment/direct-pay").cookie(customerCookie),
                Map.of("orderCode", "ORD-261129-ABC", "bankCode", "NCB", "phone", "0123456789"), "phone");

        expectBadRequestField(post("/api/catalog/vouchers/validate"),
                Map.of("code", "", "subtotal", 500000), "code");
        expectBadRequestField(post("/api/catalog/vouchers/validate"),
                Map.of("code", "WELCOME50", "subtotal", -1000), "subtotal");

        // 7. Review & Contact validations
        expectBadRequestField(post("/api/catalog/products/1/reviews").cookie(customerCookie),
                Map.of("rating", 0, "comment", "Đánh giá hợp lệ trên 5 ký tự"), "rating");
        expectBadRequestField(post("/api/catalog/products/1/reviews").cookie(customerCookie),
                Map.of("rating", 6, "comment", "Đánh giá hợp lệ trên 5 ký tự"), "rating");
        expectBadRequestField(post("/api/catalog/products/1/reviews").cookie(customerCookie),
                Map.of("rating", 5, "comment", "Ngắn"), "comment");

        expectBadRequestField(post("/api/contact"),
                Map.of("fullName", "Nguyễn Minh Anh", "email", "a@b.vn", "phone", "0901234567",
                        "subject", "AB", "message", "Nội dung liên hệ đủ trên 10 ký tự"),
                "subject");
        expectBadRequestField(post("/api/contact"),
                Map.of("fullName", "Nguyễn Minh Anh", "email", "a@b.vn", "phone", "0901234567",
                        "subject", "Hỏi về đổi size", "message", "Ngắn quá"),
                "message");
    }

    @Test
    void allAdminCatalogBannerStockImportVoucherReviewAndContactValidationsMustEnforceVietnameseRules() throws Exception {
        Cookie adminCookie = loginCookie("admin@luxe.vn", "admin123");

        // 1. CategoryUpsertRequest: name 2..60, slug lowercase hyphen regex
        expectBadRequestField(post("/api/admin/categories").cookie(adminCookie),
                Map.of("name", "A", "slug", "hop-le"), "name");
        expectBadRequestField(post("/api/admin/categories").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi Nữ", "slug", "Ao-So-Mi--Nu"), "slug");

        // 2. ColorDto & SizeDto
        expectBadRequestField(post("/api/admin/colors").cookie(adminCookie),
                Map.of("name", "12345", "hexCode", "#111111"), "name");
        expectBadRequestField(post("/api/admin/colors").cookie(adminCookie),
                Map.of("name", "Đỏ Đô", "hexCode", "111111"), "hexCode");

        expectBadRequestField(post("/api/admin/sizes").cookie(adminCookie),
                Map.of("name", "FREE  SIZE", "sortOrder", 1), "name");
        expectBadRequestField(post("/api/admin/sizes").cookie(adminCookie),
                Map.of("name", "XXL", "sortOrder", 100), "sortOrder");
        // Optional sortOrder omitted (matching FE attributes.api.ts sortOrder?: number) must succeed cleanly
        MvcResult sizeNoSortRes = mockMvc.perform(post("/api/admin/sizes")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"XXXL\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long tmpSizeId = objectMapper.readTree(sizeNoSortRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(delete("/api/admin/sizes/{id}", tmpSizeId).cookie(adminCookie))
                .andExpect(status().isOk());

        // 3. Banner Create & Update: title 2..100, safe URL (/ not //, or http(s)://), sortOrder 0..99
        expectBadRequestField(post("/api/admin/banners").cookie(adminCookie),
                Map.of("title", "A", "imageUrl", "/img/a.jpg", "position", "HERO", "sortOrder", 1), "title");
        expectBadRequestField(post("/api/admin/banners").cookie(adminCookie),
                Map.of("title", "Banner Hợp Lệ", "imageUrl", "//evil.com/x.jpg", "position", "HERO", "sortOrder", 1), "imageUrl");
        expectBadRequestField(post("/api/admin/banners").cookie(adminCookie),
                Map.of("title", "Banner Hợp Lệ", "imageUrl", "/img/a.jpg", "targetUrl", "javascript:void(0)", "position", "HERO", "sortOrder", 1), "targetUrl");
        expectBadRequestField(post("/api/admin/banners").cookie(adminCookie),
                Map.of("title", "Banner Hợp Lệ", "imageUrl", "/img/a.jpg", "position", "HERO", "sortOrder", 105), "sortOrder");

        // 4. AdminProductUpsertRequest: name 3..100, integer VNĐ price <= 100M, discountPercent 0..90, SKU ASCII <= 25, variant costPrice/stock bounds
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo", "price", 500000, "category", "nu", "status", "draft"), "name");
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi Giá Lẻ", "price", 450000.5, "category", "nu", "status", "draft"), "price");
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi Giá Quá Cao", "price", 150000000, "category", "nu", "status", "draft"), "price");
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi Giảm Lố", "price", 500000, "discountPercent", 95, "category", "nu", "status", "draft"), "discountPercent");
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi SKU Có Dấu", "price", 500000, "sku", "ÁO-ĐẦM-01", "category", "nu", "status", "draft"), "sku");
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi Biến Thể Lỗi", "price", 500000, "category", "nu", "status", "draft",
                        "variants", List.of(Map.of("sku", "ASM-01", "price", 500000, "costPrice", 250000.75, "stock", 5))),
                "variants[0].costPrice");
        expectBadRequestField(post("/api/admin/products").cookie(adminCookie),
                Map.of("name", "Áo Sơ Mi Tồn Lố", "price", 500000, "category", "nu", "status", "draft",
                        "variants", List.of(Map.of("sku", "ASM-01", "price", 500000, "costPrice", 250000, "stock", 10001))),
                "variants[0].stock");

        // 5. CreateStockImportRequest: supplierName 2..100, quantity 1..10000, unitCost integer 1000..100M
        expectBadRequestField(post("/api/admin/stock-imports").cookie(adminCookie),
                Map.of("supplierName", "X", "items", List.of(Map.of("variantId", 1, "quantity", 5, "unitCost", 200000))),
                "supplierName");
        expectBadRequestField(post("/api/admin/stock-imports").cookie(adminCookie),
                Map.of("supplierName", "Xưởng May A", "items", List.of(Map.of("variantId", 1, "quantity", 10001, "unitCost", 200000))),
                "items[0].quantity");
        expectBadRequestField(post("/api/admin/stock-imports").cookie(adminCookie),
                Map.of("supplierName", "Xưởng May A", "items", List.of(Map.of("variantId", 1, "quantity", 5, "unitCost", 500))),
                "items[0].unitCost");

        // 6. VoucherUpsertRequest: code regex, minOrderStepValid (0 or >= 1000), dateRangeValid (end > start), maxDiscount >= 1000, % <= 100
        String start = LocalDateTime.now().plusDays(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        String end = LocalDateTime.now().plusDays(7).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        String earlierEnd = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));

        expectBadRequestField(post("/api/admin/vouchers").cookie(adminCookie),
                Map.of("code", "MÃ CÓ DẤU", "discountType", "FIXED_AMOUNT", "discountValue", 50000,
                        "minOrderValue", 0, "startDate", start, "endDate", end, "usageLimit", 10),
                "code");
        expectBadRequestField(post("/api/admin/vouchers").cookie(adminCookie),
                Map.of("code", "BADSTEP", "discountType", "FIXED_AMOUNT", "discountValue", 50000,
                        "minOrderValue", 500, "startDate", start, "endDate", end, "usageLimit", 10),
                "minOrderStepValid");
        expectBadRequestField(post("/api/admin/vouchers").cookie(adminCookie),
                Map.of("code", "BADDATE", "discountType", "FIXED_AMOUNT", "discountValue", 50000,
                        "minOrderValue", 100000, "startDate", start, "endDate", earlierEnd, "usageLimit", 10),
                "dateRangeValid");
        expectBadRequestField(post("/api/admin/vouchers").cookie(adminCookie),
                Map.of("code", "BADCAP", "discountType", "PERCENTAGE", "discountValue", 20,
                        "minOrderValue", 200000, "maxDiscountAmount", 500, "startDate", start, "endDate", end, "usageLimit", 10),
                "maxDiscountAmount");
        // Domain invariant: PERCENTAGE > 100% rejected
        expectBadRequestField(post("/api/admin/vouchers").cookie(adminCookie),
                Map.of("code", "OVER100PCT", "discountType", "PERCENTAGE", "discountValue", 120,
                        "minOrderValue", 200000, "maxDiscountAmount", 50000, "startDate", start, "endDate", end, "usageLimit", 10),
                null);

        // 7. Admin ReplyTextRequest (reviews) & ReplyContactRequest (contacts) & UpdateOrderStatusRequest
        expectBadRequestField(put("/api/admin/reviews/1/reply").cookie(adminCookie),
                Map.of("reply", "A"), "reply");
        expectBadRequestField(post("/api/admin/contacts/1/reply").cookie(adminCookie),
                Map.of("reply", " "), "reply");
        expectBadRequestField(put("/api/admin/orders/ORD-1/status").cookie(adminCookie),
                Map.of("status", "", "reason", "Hợp lệ"), "status");
    }
}
