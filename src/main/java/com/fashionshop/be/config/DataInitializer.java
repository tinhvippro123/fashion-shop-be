package com.fashionshop.be.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionshop.be.domain.entity.Banner;
import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Color;
import com.fashionshop.be.domain.entity.ContactMessage;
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
import com.fashionshop.be.domain.enums.DiscountType;
import com.fashionshop.be.domain.enums.Gender;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.domain.enums.VoucherStatus;
import com.fashionshop.be.mapper.CatalogMapper;
import com.fashionshop.be.repository.BannerRepository;
import com.fashionshop.be.repository.CategoryRepository;
import com.fashionshop.be.repository.ColorRepository;
import com.fashionshop.be.repository.ContactMessageRepository;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.ReviewRepository;
import com.fashionshop.be.repository.SizeRepository;
import com.fashionshop.be.repository.StockImportRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.repository.VoucherRepository;
import com.fashionshop.be.repository.WishlistRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ColorRepository colorRepository;
    private final SizeRepository sizeRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final StockImportRepository stockImportRepository;
    private final VoucherRepository voucherRepository;
    private final OrderRepository orderRepository;
    private final ReviewRepository reviewRepository;
    private final WishlistRepository wishlistRepository;
    private final BannerRepository bannerRepository;
    private final ContactMessageRepository contactMessageRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final Environment environment;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private boolean isCloudProfile() {
        return Arrays.asList(environment.getActiveProfiles()).contains("postgres");
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (isCloudProfile()) {
            runCloudSeedAndMigration();
            return;
        }

        if (userRepository.count() > 0) {
            sanitizeLegacyDataIfNeeded();
            seedBannersIfEmpty();
            seedContactsIfEmpty();
            return;
        }

        // 1. Seed Users & Addresses
        User admin = userRepository.save(User.builder()
                .email("admin@luxe.vn")
                .password(passwordEncoder.encode("admin123"))
                .fullName("Quản Trị Viên LUXE")
                .phone("0909888999")
                .gender(Gender.MALE)
                .dateOfBirth(LocalDate.of(1995, 5, 20))
                .role(Role.ADMIN)
                .status(UserStatus.ACTIVE)
                .build());

        User customer1 = userRepository.save(User.builder()
                .email("khachhang@gmail.com")
                .password(passwordEncoder.encode("123456"))
                .fullName("Nguyễn Minh Anh")
                .phone("0901234567")
                .gender(Gender.FEMALE)
                .dateOfBirth(LocalDate.of(2000, 8, 15))
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        User customer2 = userRepository.save(User.builder()
                .email("tranthibao@gmail.com")
                .password(passwordEncoder.encode("123456"))
                .fullName("Trần Thị Bảo Ngọc")
                .phone("0912345678")
                .gender(Gender.FEMALE)
                .dateOfBirth(LocalDate.of(1998, 11, 2))
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        User customer3 = userRepository.save(User.builder()
                .email("lehoangnam@gmail.com")
                .password(passwordEncoder.encode("123456"))
                .fullName("Lê Hoàng Nam")
                .phone("0987654321")
                .gender(Gender.MALE)
                .dateOfBirth(LocalDate.of(1997, 3, 10))
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        customer1.addAddress(UserAddress.builder()
                .user(customer1)
                .recipientName("Nguyễn Minh Anh")
                .phone("0901234567")
                .province("TP. Hồ Chí Minh")
                .district("Quận 1")
                .ward("Phường Bến Nghé")
                .streetAddress("68 Nguyễn Huệ")
                .fullAddress("68 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh")
                .isDefault(true)
                .build());
        userRepository.save(customer1);

        customer2.addAddress(UserAddress.builder()
                .user(customer2)
                .recipientName("Trần Thị Bảo Ngọc")
                .phone("0912345678")
                .province("Thành phố Hà Nội")
                .district("Quận Hoàn Kiếm")
                .ward("Phường Tràng Tiền")
                .streetAddress("25 Tràng Tiền")
                .fullAddress("25 Tràng Tiền, Phường Tràng Tiền, Quận Hoàn Kiếm, Thành phố Hà Nội")
                .isDefault(true)
                .build());
        userRepository.save(customer2);

        // 2. Seed Categories (Hierarchy 3 Cấp: Root (Nam/Nữ) -> Level 2 (Áo, Quần, Đầm, Chân váy) -> Level 3 (Chi tiết theo LUXE))
        // --- LEVEL 1: ROOT ---
        Category catNu = categoryRepository.save(Category.builder()
                .name("Thời trang Nữ")
                .slug("nu")
                .description("Bộ sưu tập thời trang công sở & dạo phố cao cấp dành cho phái đẹp")
                .isActive(true)
                .build());

        Category catNam = categoryRepository.save(Category.builder()
                .name("Thời trang Nam")
                .slug("nam")
                .description("Trang phục lịch lãm, hiện đại dành cho quý ông")
                .isActive(true)
                .build());

        // --- LEVEL 2: NHÓM DANH MỤC NỮ ---
        Category catAoNu = categoryRepository.save(Category.builder()
                .parent(catNu).name("Áo Nữ").slug("ao-nu").description("Áo sơ mi, áo khoác phái đẹp").isActive(true).build());
        Category catDamNu = categoryRepository.save(Category.builder()
                .parent(catNu).name("Đầm").slug("dam-nu").description("Đầm chữ A, đầm công sở thanh lịch").isActive(true).build());
        Category catQuanNu = categoryRepository.save(Category.builder()
                .parent(catNu).name("Quần Nữ").slug("quan-nu").description("Quần âu thanh lịch").isActive(true).build());
        Category catChanVayNu = categoryRepository.save(Category.builder()
                .parent(catNu).name("Chân Váy").slug("chan-vay-nu").description("Chân váy chữ A, chân váy xòe").isActive(true).build());

        // --- LEVEL 3: CHI TIẾT DANH MỤC NỮ (Gắn sản phẩm) ---
        Category catSoMiNu = categoryRepository.save(Category.builder()
                .parent(catAoNu).name("Áo sơ mi").slug("ao-so-mi-nu").description("Áo sơ mi lụa, sơ mi công sở").isActive(true).build());
        Category catKhoacNu = categoryRepository.save(Category.builder()
                .parent(catAoNu).name("Áo khoác").slug("ao-khoac-nu").description("Áo khoác dạ tweed, áo jacket").isActive(true).build());

        Category catDamXoeNu = categoryRepository.save(Category.builder()
                .parent(catDamNu).name("Đầm chữ A").slug("dam-xoe-nu").description("Đầm chữ A xếp ly, dáng xòe bay bổng").isActive(true).build());
        Category catDamCongSoNu = categoryRepository.save(Category.builder()
                .parent(catDamNu).name("Đầm công sở").slug("dam-cong-so-nu").description("Đầm công sở thanh lịch, đầm lụa sang trọng").isActive(true).build());

        Category catQuanAuNu = categoryRepository.save(Category.builder()
                .parent(catQuanNu).name("Quần âu").slug("quan-au-nu").description("Quần âu ống loe, quần suông Tuytsi tôn dáng").isActive(true).build());

        Category catChanVayANu = categoryRepository.save(Category.builder()
                .parent(catChanVayNu).name("Chân váy chữ A").slug("chan-vay-a-nu").description("Chân váy chữ A, chân váy midi xẻ tà").isActive(true).build());
        Category catChanVayXoeNu = categoryRepository.save(Category.builder()
                .parent(catChanVayNu).name("Chân váy xòe").slug("chan-vay-xoe-nu").description("Chân váy xếp ly, ren hai lớp bồng bềnh").isActive(true).build());

        // --- LEVEL 2: NHÓM DANH MỤC NAM ---
        Category catAoNam = categoryRepository.save(Category.builder()
                .parent(catNam).name("Áo Nam").slug("ao-nam").description("Áo sơ mi, áo polo và áo khoác nam").isActive(true).build());
        Category catQuanNam = categoryRepository.save(Category.builder()
                .parent(catNam).name("Quần Nam").slug("quan-nam").description("Quần dài và quần short chuẩn phom").isActive(true).build());

        // --- LEVEL 3: CHI TIẾT DANH MỤC NAM (Gắn sản phẩm) ---
        Category catPoloNam = categoryRepository.save(Category.builder()
                .parent(catAoNam).name("Áo polo").slug("ao-polo-nam").description("Áo polo Cool Air, modal, len dệt kim").isActive(true).build());
        Category catSoMiNam = categoryRepository.save(Category.builder()
                .parent(catAoNam).name("Áo sơ mi").slug("ao-so-mi-nam").description("Áo sơ mi caro, denim và regular fit").isActive(true).build());
        Category catKhoacNam = categoryRepository.save(Category.builder()
                .parent(catAoNam).name("Áo khoác").slug("ao-khoac-nam").description("Áo khoác dạ lông cừu, bomber và áo nỉ").isActive(true).build());

        Category catQuanDaiNam = categoryRepository.save(Category.builder()
                .parent(catQuanNam).name("Quần dài").slug("quan-dai-nam").description("Quần dài kaki, quần âu chuẩn phom").isActive(true).build());
        Category catQuanShortNam = categoryRepository.save(Category.builder()
                .parent(catQuanNam).name("Quần short").slug("quan-short-nam").description("Quần short regular cotton thoải mái").isActive(true).build());

        // 3. Seed Colors & Sizes
        colorRepository.save(Color.builder().name("Đen").hexCode("#111111").build());
        colorRepository.save(Color.builder().name("Trắng").hexCode("#FFFFFF").build());
        colorRepository.save(Color.builder().name("Kem Be").hexCode("#E8DCC8").build());
        colorRepository.save(Color.builder().name("Xanh Navy").hexCode("#1B365D").build());
        colorRepository.save(Color.builder().name("Đỏ Ruby").hexCode("#A61C1C").build());
        colorRepository.save(Color.builder().name("Xám Nhạt").hexCode("#D1D5DB").build());

        Size sS = sizeRepository.save(Size.builder().name("S").sortOrder(1).build());
        Size sM = sizeRepository.save(Size.builder().name("M").sortOrder(2).build());
        Size sL = sizeRepository.save(Size.builder().name("L").sortOrder(3).build());
        Size sXL = sizeRepository.save(Size.builder().name("XL").sortOrder(4).build());
        List<Size> standardSizes = List.of(sS, sM, sL, sXL);

        // 4. Seed 41 Realistic Fashion Products across 12 Subcategories for LUXE Catalog
        Map<String, Category> catMap = Map.ofEntries(
                Map.entry("ao-so-mi-nu", catSoMiNu),
                Map.entry("ao-khoac-nu", catKhoacNu),
                Map.entry("dam-xoe-nu", catDamXoeNu),
                Map.entry("dam-cong-so-nu", catDamCongSoNu),
                Map.entry("quan-au-nu", catQuanAuNu),
                Map.entry("chan-vay-a-nu", catChanVayANu),
                Map.entry("chan-vay-xoe-nu", catChanVayXoeNu),
                Map.entry("ao-so-mi-nam", catSoMiNam),
                Map.entry("ao-polo-nam", catPoloNam),
                Map.entry("ao-khoac-nam", catKhoacNam),
                Map.entry("quan-dai-nam", catQuanDaiNam),
                Map.entry("quan-short-nam", catQuanShortNam)
        );
        List<Product> luxeProducts = seedProductsFromLuxeJson(catMap, standardSizes);

        Product p1 = luxeProducts.get(0);
        Product p2 = luxeProducts.size() > 1 ? luxeProducts.get(1) : p1;
        Product p3 = luxeProducts.size() > 2 ? luxeProducts.get(2) : p1;
        Product p7 = luxeProducts.stream()
                .filter(p -> p.getCategory() != null && "ao-so-mi-nam".equals(p.getCategory().getSlug()))
                .findFirst()
                .orElse(p1);
        Product p9 = luxeProducts.stream()
                .filter(p -> p.getCategory() != null && "ao-khoac-nam".equals(p.getCategory().getSlug()))
                .findFirst()
                .orElse(p7);

        // 5. Seed Stock Imports (Phiếu Nhập Kho) demonstrating OOP importStock
        ProductVariant v1 = p1.getProductColors().get(0).getVariants().get(0);
        ProductVariant v2 = p7.getProductColors().get(0).getVariants().get(1);
        ProductVariant v3 = p9.getProductColors().get(0).getVariants().get(1);

        StockImport import1 = StockImport.builder()
                .importCode("NK-261010-1001")
                .supplierName("Xưởng May Thời Trang Cao Cấp Đông Á")
                .note("Nhập lô hàng Thu Đông đợt 1")
                .createdByEmail(admin.getEmail())
                .build();
        v1.importStock(20, new BigDecimal("620000"));
        v2.importStock(25, new BigDecimal("420000"));
        import1.addItem(StockImportItem.builder()
                .variant(v1).quantity(20).unitCost(new BigDecimal("620000")).subtotal(new BigDecimal("12400000")).build());
        import1.addItem(StockImportItem.builder()
                .variant(v2).quantity(25).unitCost(new BigDecimal("420000")).subtotal(new BigDecimal("10500000")).build());
        stockImportRepository.save(import1);

        StockImport import2 = StockImport.builder()
                .importCode("NK-261022-1002")
                .supplierName("Công ty Dệt May Sài Gòn LUXE")
                .note("Bổ sung tồn kho Blazer nam")
                .createdByEmail(admin.getEmail())
                .build();
        v3.importStock(10, new BigDecimal("920000"));
        import2.addItem(StockImportItem.builder()
                .variant(v3).quantity(10).unitCost(new BigDecimal("920000")).subtotal(new BigDecimal("9200000")).build());
        stockImportRepository.save(import2);

        // 6. Seed Vouchers
        voucherRepository.save(Voucher.builder()
                .code("WELCOME50")
                .name("Chào bạn mới giảm 50.000đ")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("50000"))
                .minOrderValue(new BigDecimal("300000"))
                .startDate(LocalDateTime.now().minusMonths(1))
                .endDate(LocalDateTime.now().plusMonths(3))
                .usageLimit(200)
                .usedCount(14)
                .status(VoucherStatus.ACTIVE)
                .build());

        voucherRepository.save(Voucher.builder()
                .code("LUXE10")
                .name("Ưu đãi 10% tối đa 150.000đ")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("10"))
                .minOrderValue(new BigDecimal("600000"))
                .maxDiscountAmount(new BigDecimal("150000"))
                .startDate(LocalDateTime.now().minusDays(15))
                .endDate(LocalDateTime.now().plusMonths(2))
                .usageLimit(100)
                .usedCount(28)
                .status(VoucherStatus.ACTIVE)
                .build());

        voucherRepository.save(Voucher.builder()
                .code("VIP200")
                .name("Đặc quyền đơn từ 2 triệu giảm 200.000đ")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("200000"))
                .minOrderValue(new BigDecimal("2000000"))
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().plusMonths(2))
                .usageLimit(50)
                .usedCount(7)
                .status(VoucherStatus.ACTIVE)
                .build());

        voucherRepository.save(Voucher.builder()
                .code("BLACKFRIDAY20")
                .name("Siêu hội cuối năm giảm 20%")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("20"))
                .minOrderValue(new BigDecimal("1000000"))
                .maxDiscountAmount(new BigDecimal("300000"))
                .startDate(LocalDateTime.now().plusDays(10))
                .endDate(LocalDateTime.now().plusMonths(2))
                .usageLimit(150)
                .usedCount(0)
                .status(VoucherStatus.SCHEDULED)
                .build());

        // 7. Seed Sample Orders across recent months for Dashboard Charts
        seedHistoricalOrder("ORD-260715-8001", customer1, p1, 2, OrderStatus.COMPLETED, PaymentMethod.BANK_TRANSFER,
                PaymentStatus.PAID, "LUXE10", new BigDecimal("150000"), LocalDateTime.now().minusMonths(3));
        seedHistoricalOrder("ORD-260818-8002", customer2, p7, 3, OrderStatus.COMPLETED, PaymentMethod.COD,
                PaymentStatus.PAID, "WELCOME50", new BigDecimal("50000"), LocalDateTime.now().minusMonths(2));
        seedHistoricalOrder("ORD-260920-8003", customer3, p9, 1, OrderStatus.COMPLETED, PaymentMethod.BANK_TRANSFER,
                PaymentStatus.PAID, null, BigDecimal.ZERO, LocalDateTime.now().minusMonths(1));
        seedHistoricalOrder("ORD-261025-8004", customer1, p2, 1, OrderStatus.SHIPPING, PaymentMethod.COD,
                PaymentStatus.UNPAID, null, BigDecimal.ZERO, LocalDateTime.now().minusDays(3));
        seedHistoricalOrder("ORD-261028-8005", customer2, p3, 2, OrderStatus.PENDING, PaymentMethod.COD,
                PaymentStatus.UNPAID, "WELCOME50", new BigDecimal("50000"), LocalDateTime.now().minusHours(5));

        // 8. Seed Reviews & Wishlist
        reviewRepository.save(Review.builder()
                .user(customer1).product(p1).rating(5)
                .comment("Chất lụa cực kỳ mát và mềm, mặc đi làm ai cũng khen sang! Sẽ tiếp tục ủng hộ LUXE.")
                .adminReply("Cảm ơn chị Minh Anh đã tin chọn thiết kế của LUXE ạ!")
                .isVisible(true).build());
        reviewRepository.save(Review.builder()
                .user(customer2).product(p1).rating(5)
                .comment("Đường may tỉ mỉ, đóng gói hộp giấy thơm tho chỉn chu.")
                .isVisible(true).build());
        reviewRepository.save(Review.builder()
                .user(customer3).product(p7).rating(4)
                .comment("Áo sơ mi bamboo mặc thoáng, giặt máy không bị nhăn nhiều, rất đáng tiền.")
                .isVisible(true).build());

        wishlistRepository.save(Wishlist.builder().user(customer1).product(p1).build());
        wishlistRepository.save(Wishlist.builder().user(customer1).product(p3).build());
        seedBannersIfEmpty();
        seedContactsIfEmpty();
    }

    private void seedBannersIfEmpty() {
        if (bannerRepository.count() > 0) {
            return;
        }

        // 1. HERO Banners
        bannerRepository.save(Banner.builder()
                .title("BỘ SƯU TẬP THỜI TRANG NỮ")
                .subtitle("Thanh lịch, hiện đại và cuốn hút trong từng đường nét")
                .imageUrl("/client/img/banner-1.jpg")
                .targetUrl("/danh-muc/nu")
                .position(BannerPosition.HERO)
                .sortOrder(1)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("XU HƯỚNG THỜI TRANG NAM")
                .subtitle("Phong cách lịch lãm, bản lĩnh phái mạnh")
                .imageUrl("/client/img/banner-2.jpg")
                .targetUrl("/danh-muc/nam")
                .position(BannerPosition.HERO)
                .sortOrder(2)
                .isActive(true)
                .build());

        // 2. FEATURED Banners (Featured Categories on Home)
        bannerRepository.save(Banner.builder()
                .title("ĐẦM")
                .subtitle("BST Đầm thanh lịch, sang trọng")
                .imageUrl("/uploads/products/002eab5bd95091694139ae9e8f046007.webp")
                .targetUrl("/danh-muc/dam-nu")
                .position(BannerPosition.FEATURED)
                .sortOrder(1)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("ÁO NỮ")
                .subtitle("Sơ mi & áo kiểu nữ tính, hiện đại")
                .imageUrl("/uploads/products/f4a49449c18a61d9d49c0f976bc56606.webp")
                .targetUrl("/danh-muc/ao-nu")
                .position(BannerPosition.FEATURED)
                .sortOrder(2)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("ÁO NAM")
                .subtitle("Polo, sơ mi chuẩn phom lịch lãm")
                .imageUrl("/uploads/products/9278e16772c52fe0c41b035b775a2f9c.jpg")
                .targetUrl("/danh-muc/ao-nam")
                .position(BannerPosition.FEATURED)
                .sortOrder(3)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("SẢN PHẨM SALE")
                .subtitle("Ưu đãi đặc biệt giảm đến 50%")
                .imageUrl("/uploads/products/0284007651a63e1aa34493daa2754ba1.webp")
                .targetUrl("/danh-muc/sale")
                .position(BannerPosition.FEATURED)
                .sortOrder(4)
                .isActive(true)
                .build());

        log.info("Initialized default banners (2 HERO, 4 FEATURED).");
    }

    private void seedContactsIfEmpty() {
        if (contactMessageRepository.count() > 0) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        ContactMessage c1 = ContactMessage.builder()
                .fullName("Nguyễn Minh Anh")
                .email("khachhang@gmail.com")
                .phone("0901234567")
                .subject("Tư vấn chọn size & sản phẩm")
                .message("Chào LUXE, mình cao 1m62 nặng 51kg, số đo vòng eo 67cm thì mặc mẫu Đầm A xếp ly Rose Cobalt (LX-W001) size S hay size M sẽ vừa đẹp ạ?")
                .build();
        c1.reply("Chào Minh Anh, với chiều cao 1m62, cân nặng 51kg và vòng eo 67cm thì bạn chọn size M của mẫu Đầm A xếp ly Rose Cobalt sẽ ôm nhẹ phần eo vừa vặn và thoải mái nhất khi di chuyển nhé!");
        c1 = contactMessageRepository.save(c1);
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ?, replied_at = ? WHERE id = ?",
                now.minusDays(8).withHour(10).withMinute(15),
                now.minusDays(8).withHour(11).withMinute(5),
                now.minusDays(8).withHour(11).withMinute(5),
                c1.getId()
        );

        ContactMessage c2 = ContactMessage.builder()
                .fullName("Lê Hoàng Nam")
                .email("lehoangnam@gmail.com")
                .phone("0987654321")
                .subject("Đổi trả & Bảo hành")
                .message("Mình vừa nhận mẫu Wool Jacket - Áo khoác sơ mi dạ lông cừu (LX-M011) màu Be rất ưng form. Shop cho mình hỏi mẫu này giặt hấp ở tiệm hay tự giặt tay ở nhà được không ạ?")
                .build();
        c2.reply("Cảm ơn Hoàng Nam đã tin chọn LUXE! Đối với dòng Wool Jacket 100% dạ lông cừu khâu tay (LX-M011), bạn bắt buộc chỉ giặt khô (Dry Clean) tại tiệm chuyên nghiệp, tuyệt đối không giặt nước để giữ nguyên bề mặt sợi lông cừu và phom vai áo nhé.");
        c2 = contactMessageRepository.save(c2);
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ?, replied_at = ? WHERE id = ?",
                now.minusDays(5).withHour(14).withMinute(30),
                now.minusDays(5).withHour(15).withMinute(12),
                now.minusDays(5).withHour(15).withMinute(12),
                c2.getId()
        );

        ContactMessage c3 = ContactMessage.builder()
                .fullName("Trần Thị Bảo Ngọc")
                .email("tranthibao@gmail.com")
                .phone("0912345678")
                .subject("Hỗ trợ đơn hàng")
                .message("Shop kiểm tra giúp mình đơn hàng giao về 25 Tràng Tiền, Quận Hoàn Kiếm, Hà Nội dự kiến hôm nào nhận được hàng vậy ạ? Mình cần kịp diện đi họp đầu tuần tới.")
                .build();
        c3.reply("Chào Bảo Ngọc, đơn hàng của bạn đã được bàn giao cho đơn vị chuyển phát nhanh và dự kiến giao tới địa chỉ Tràng Tiền, Hà Nội trong vòng 2 - 3 ngày làm việc (trước thứ Bảy tuần này). Bạn có thể theo dõi hành trình trực tiếp tại mục Tra cứu đơn hàng nhé!");
        c3 = contactMessageRepository.save(c3);
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ?, replied_at = ? WHERE id = ?",
                now.minusDays(3).withHour(9).withMinute(20),
                now.minusDays(3).withHour(9).withMinute(55),
                now.minusDays(3).withHour(9).withMinute(55),
                c3.getId()
        );

        ContactMessage c4 = contactMessageRepository.save(ContactMessage.builder()
                .fullName("Phạm Thu Hà")
                .email("phamthuha.work@gmail.com")
                .phone("0938112233")
                .subject("Tư vấn chọn size & sản phẩm")
                .message("Cho mình hỏi mẫu Áo khoác Elysian Tweed (LX-W015) màu Vàng kem hiện còn sẵn size S không ạ? Mình cao 1m60 nặng 47kg mặc khoác ngoài đầm liền có bị kích vai không shop?")
                .build());
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ? WHERE id = ?",
                now.minusDays(1).withHour(19).withMinute(40),
                now.minusDays(1).withHour(19).withMinute(40),
                c4.getId()
        );

        ContactMessage c5 = contactMessageRepository.save(ContactMessage.builder()
                .fullName("Đặng Quốc Khánh")
                .email("quockhanh.dang@gmail.com")
                .phone("0974556677")
                .subject("Đổi trả & Bảo hành")
                .message("Mình mới nhận Áo Polo Cool Air Relax (LX-M006) màu Đen size M chiều qua nhưng mặc hơi ôm phần vai, áo còn nguyên tag chưa giặt. Nhờ CSKH hướng dẫn mình thủ tục đổi sang size L nhé!")
                .build());
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ? WHERE id = ?",
                now.minusHours(9),
                now.minusHours(9),
                c5.getId()
        );

        ContactMessage c6 = contactMessageRepository.save(ContactMessage.builder()
                .fullName("Võ Ngọc Lan")
                .email("ngoclan.vo@gmail.com")
                .phone("0919887766")
                .subject("Hợp tác & Góp ý")
                .message("Mình rất thích chất vải của mẫu Áo sơ mi lụa cổ V (LX-W009) vừa mua tuần trước, mặc đi làm mát và đứng phom. Hy vọng BST tới LUXE ra thêm tông xanh pastel hoặc hồng phấn cho dòng sơ mi lụa này ạ!")
                .build());
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ? WHERE id = ?",
                now.minusHours(3),
                now.minusHours(3),
                c6.getId()
        );

        log.info("Initialized 6 sample customer contact messages (3 REPLIED, 3 NEW).");
    }

    private void sanitizeLegacyDataIfNeeded() {
        try {
            jdbcTemplate.update("UPDATE users SET gender = 'FEMALE' WHERE gender IS NULL");
            jdbcTemplate.update("UPDATE users SET date_of_birth = DATE '2000-08-15' WHERE date_of_birth IS NULL");
            jdbcTemplate.update("UPDATE banners SET title = 'ĐẦM' WHERE title = 'ĐẦM & CHÂN VÁY'");
            jdbcTemplate.update("UPDATE banners SET title = 'ÁO NAM' WHERE title = 'ÁO POLO & SƠ MI NAM'");
            jdbcTemplate.update("UPDATE banners SET title = 'SẢN PHẨM SALE' WHERE title = 'ƯU ĐÃI ĐẶC BIỆT'");
            jdbcTemplate.update("UPDATE notifications SET updated_at = COALESCE(created_at, CURRENT_TIMESTAMP) WHERE updated_at IS NULL");
            jdbcTemplate.update("UPDATE products SET is_new = FALSE WHERE is_new = TRUE AND is_best_seller = TRUE");
        } catch (Exception e) {
            log.warn("Notice in user sanitize: {}", e.getMessage());
        }

        // Dọn sạch sản phẩm nháp/test thủ công (VD: 'Test' / 'LUXE-69663') chưa phát sinh đơn hàng
        try {
            List<Long> testProductIds = jdbcTemplate.queryForList(
                    "SELECT p.id FROM products p " +
                    "WHERE (LOWER(TRIM(p.name)) = 'test' OR UPPER(TRIM(p.sku_prefix)) = 'LUXE-69663') " +
                    "AND NOT EXISTS (SELECT 1 FROM order_items oi WHERE oi.product_id = p.id)",
                    Long.class
            );
            for (Long testProdId : testProductIds) {
                jdbcTemplate.update(
                        "DELETE FROM stock_import_items WHERE variant_id IN (" +
                        "  SELECT pv.id FROM product_variants pv " +
                        "  JOIN product_colors pc ON pc.id = pv.product_color_id " +
                        "  WHERE pc.product_id = ?" +
                        ")",
                        testProdId
                );
                jdbcTemplate.update(
                        "DELETE FROM stock_imports WHERE NOT EXISTS (" +
                        "  SELECT 1 FROM stock_import_items sii WHERE sii.stock_import_id = stock_imports.id" +
                        ")"
                );
                jdbcTemplate.update(
                        "DELETE FROM cart_items WHERE variant_id IN (" +
                        "  SELECT pv.id FROM product_variants pv " +
                        "  JOIN product_colors pc ON pc.id = pv.product_color_id " +
                        "  WHERE pc.product_id = ?" +
                        ")",
                        testProdId
                );
                jdbcTemplate.update("DELETE FROM wishlists WHERE product_id = ?", testProdId);
                jdbcTemplate.update("DELETE FROM reviews WHERE product_id = ?", testProdId);
                jdbcTemplate.update(
                        "DELETE FROM product_images WHERE product_color_id IN (" +
                        "  SELECT id FROM product_colors WHERE product_id = ?" +
                        ")",
                        testProdId
                );
                jdbcTemplate.update(
                        "DELETE FROM product_variants WHERE product_color_id IN (" +
                        "  SELECT id FROM product_colors WHERE product_id = ?" +
                        ")",
                        testProdId
                );
                jdbcTemplate.update("DELETE FROM product_colors WHERE product_id = ?", testProdId);
                jdbcTemplate.update("DELETE FROM products WHERE id = ?", testProdId);
                log.info("Removed manual test product id={} cleanly.", testProdId);
            }
        } catch (Exception e) {
            log.warn("Notice in test product cleanup: {}", e.getMessage());
        }

        try {
            jdbcTemplate.update("DELETE FROM product_images WHERE image_url NOT LIKE 'products/%' AND image_url NOT LIKE '/uploads/%' AND image_url NOT LIKE 'http%' AND (image_url LIKE '%.webp' OR image_url LIKE '%-%-%-%-%.webp')");
            jdbcTemplate.update(
                    "UPDATE order_items oi SET image_url = (" +
                    "  SELECT pi.image_url FROM product_images pi " +
                    "  JOIN product_colors pc ON pc.id = pi.product_color_id " +
                    "  JOIN product_variants pv ON pv.product_color_id = pc.id " +
                    "  WHERE pv.id = oi.variant_id " +
                    "  ORDER BY pi.display_order ASC LIMIT 1" +
                    ") WHERE oi.image_url LIKE '%.webp' AND oi.image_url NOT LIKE 'products/%' AND oi.image_url NOT LIKE '/uploads/%' AND oi.image_url NOT LIKE 'http%'"
            );
        } catch (Exception e) {
            log.warn("Notice in image cleanup: {}", e.getMessage());
        }

        // Dọn dẹp an toàn size M2 và L2: gộp tồn kho biến thể M2 -> M, L2 -> L và xóa size M2, L2
        try {
            mergeAndRemoveSize("M2", "M");
            mergeAndRemoveSize("L2", "L");
        } catch (Exception e) {
            log.warn("Notice in mergeAndRemoveSize: {}", e.getMessage());
        }

        // Chuẩn hóa tên màu sắc lạ trong bảng colors
        try {
            Map<String, String> colorFixes = Map.ofEntries(
                    Map.entry("Xám đậm thanh lịch.", "Xám đậm"),
                    Map.entry("Xám đậm thanh lịch", "Xám đậm"),
                    Map.entry("Họa tiết Xanh bơ", "Xanh bơ"),
                    Map.entry("Họa tiết Xanh bầu trời", "Xanh da trời"),
                    Map.entry("Kẻ Bạc hà", "Bạc hà"),
                    Map.entry("Kẻ Xanh cổ vịt đậm", "Xanh cổ vịt"),
                    Map.entry("Khói đậm", "Xám khói"),
                    Map.entry("Be vàng", "Be"),
                    Map.entry("Ghi sáng", "Ghi"),
                    Map.entry("Ghi khói", "Ghi"),
                    Map.entry("Nâu rêu", "Nâu"),
                    Map.entry("Nâu socola", "Nâu")
            );
            for (Map.Entry<String, String> entry : colorFixes.entrySet()) {
                Optional<Color> badCol = colorRepository.findByNameIgnoreCase(entry.getKey());
                if (badCol.isPresent()) {
                    Optional<Color> goodCol = colorRepository.findByNameIgnoreCase(entry.getValue());
                    if (goodCol.isPresent()) {
                        try {
                            jdbcTemplate.update("UPDATE product_colors SET color_id = ? WHERE color_id = ?", goodCol.get().getId(), badCol.get().getId());
                            colorRepository.delete(badCol.get());
                        } catch (Exception ignored) {}
                    } else {
                        Color col = badCol.get();
                        col.rename(entry.getValue());
                        colorRepository.save(col);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Notice in colorFixes: {}", e.getMessage());
        }

        // Đồng bộ toàn bộ mô tả HTML và hình ảnh đầy đủ từ luxe-products.json
        try {
            syncLuxeProductsData();
        } catch (Exception e) {
            log.warn("Notice in syncLuxeProductsData: {}", e.getMessage());
        }

        try {
            if (productRepository.count() < 20) {
                Map<String, Category> map = new HashMap<>();
                categoryRepository.findAll().forEach(c -> map.put(c.getSlug(), c));
                if (!map.isEmpty()) {
                    List<Size> standardSizes = sizeRepository.findAllByOrderBySortOrderAscIdAsc();
                    seedProductsFromLuxeJson(map, standardSizes);
                }
            }
        } catch (Exception e) {
            log.warn("Notice in seedProductsFromLuxeJson: {}", e.getMessage());
        }

        // Tạo phiếu nhập kho toàn diện cho tất cả các sản phẩm chưa có chứng từ nhập kho
        seedStockImportsForAllProductsIfNeeded();

        // Đồng bộ tự động các địa chỉ từ đơn hàng vào sổ địa chỉ người dùng nếu chưa có
        syncAddressesFromOrders();
    }

    private void syncAddressesFromOrders() {
        try {
            List<Order> orders = orderRepository.findAll();
            int count = 0;
            for (Order order : orders) {
                User user = order.getUser();
                if (user == null && order.getRecipientEmail() != null && !order.getRecipientEmail().isBlank()) {
                    user = userRepository.findByEmailIgnoreCase(order.getRecipientEmail().trim()).orElse(null);
                    if (user != null) {
                        order.attachCustomerIfAbsent(user);
                        orderRepository.save(order);
                    }
                }
                if (user == null) {
                    continue;
                }

                String shippingAddr = order.getShippingAddress();
                if (shippingAddr == null || shippingAddr.isBlank()) {
                    continue;
                }

                if (user.syncShippingAddressIfAbsent(order.getRecipientName(), order.getRecipientPhone(), shippingAddr)) {
                    userRepository.save(user);
                    count++;
                    log.info("Synced address from order {} for user {}", order.getOrderCode(), user.getEmail());
                }
            }
            if (count > 0) {
                log.info("Finished syncing {} addresses from orders into user address books.", count);
            }
        } catch (Exception e) {
            log.warn("Notice in syncAddressesFromOrders: {}", e.getMessage(), e);
        }
    }

    private void seedStockImportsForAllProductsIfNeeded() {
        try {
            List<Long> importedVariantIds = jdbcTemplate.queryForList(
                    "SELECT DISTINCT variant_id FROM stock_import_items", Long.class);
            Set<Long> importedSet = new HashSet<>(importedVariantIds);

            List<ProductVariant> allVariants = productVariantRepository.findAll();
            List<ProductVariant> unimportedVariants = allVariants.stream()
                    .filter(v -> !importedSet.contains(v.getId()))
                    .toList();

            if (unimportedVariants.isEmpty()) {
                log.info("All product variants already have corresponding stock import receipts.");
                return;
            }

            log.info("Found {} product variants without stock import receipts. Creating batch stock import receipts...", unimportedVariants.size());

            String[] suppliers = {
                    "Xưởng May Thời Trang Cao Cấp Đông Á",
                    "Công ty Dệt May Sài Gòn LUXE",
                    "Xưởng May Veston & Dạ Hà Nội",
                    "Nhà Cung Cấp Phụ Kiện & Thiết Kế LUXE Prime"
            };
            String[] notes = {
                    "Nhập lô hàng thời trang công sở Nữ Thu Đông đợt 1",
                    "Nhập lô hàng thời trang Nam cao cấp (Polo, Sơ mi, Quần âu)",
                    "Nhập bộ sưu tập Áo khoác & Đầm thiết kế cao cấp",
                    "Nhập bổ sung toàn bộ size và màu các mẫu thiết kế mới"
            };

            int batchSize = (int) Math.ceil((double) unimportedVariants.size() / suppliers.length);
            for (int i = 0; i < suppliers.length; i++) {
                int fromIndex = i * batchSize;
                if (fromIndex >= unimportedVariants.size()) break;
                int toIndex = Math.min(fromIndex + batchSize, unimportedVariants.size());
                List<ProductVariant> batch = unimportedVariants.subList(fromIndex, toIndex);
                if (batch.isEmpty()) continue;

                String code = "NK-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd")) + "-" + (2001 + i);
                StockImport receipt = StockImport.builder()
                        .importCode(code)
                        .supplierName(suppliers[i])
                        .note(notes[i])
                        .createdByEmail("admin@luxe.vn")
                        .build();

                for (ProductVariant v : batch) {
                    int qty = v.getStock() > 0 ? v.getStock() : 20;
                    BigDecimal cost = (v.getCostPrice() != null && v.getCostPrice().compareTo(BigDecimal.ZERO) > 0)
                            ? v.getCostPrice()
                            : (v.getPrice() != null && v.getPrice().compareTo(BigDecimal.ZERO) > 0
                                ? ProductVariant.estimateDefaultCostPrice(v.getPrice())
                                : new BigDecimal("450000"));

                    if (v.getStock() <= 0) {
                        v.importStock(qty, cost);
                    } else if (v.getCostPrice() == null || v.getCostPrice().compareTo(BigDecimal.ZERO) <= 0) {
                        v.updateCostPrice(cost);
                    }
                    productVariantRepository.save(v);

                    StockImportItem item = StockImportItem.builder()
                            .variant(v)
                            .quantity(qty)
                            .unitCost(cost)
                            .subtotal(cost.multiply(BigDecimal.valueOf(qty)))
                            .build();
                    receipt.addItem(item);
                }

                stockImportRepository.save(receipt);
            }
            log.info("Successfully seeded stock import receipts covering all {} product variants.", unimportedVariants.size());
        } catch (Exception e) {
            log.warn("Notice in seedStockImportsForAllProductsIfNeeded: {}", e.getMessage(), e);
        }
    }

    private void mergeAndRemoveSize(String fromSizeName, String toSizeName) {
        try {
            Optional<Size> fromOpt = sizeRepository.findByNameIgnoreCase(fromSizeName);
            Optional<Size> toOpt = sizeRepository.findByNameIgnoreCase(toSizeName);
            if (fromOpt.isEmpty()) {
                jdbcTemplate.update("DELETE FROM sizes WHERE UPPER(name) = ?", fromSizeName.toUpperCase());
                return;
            }

            Long fromId = fromOpt.get().getId();
            if (toOpt.isPresent()) {
                Long toId = toOpt.get().getId();
                List<Map<String, Object>> fromVariants = jdbcTemplate.queryForList(
                        "SELECT id, product_color_id, stock FROM product_variants WHERE size_id = ?", fromId);
                for (Map<String, Object> fv : fromVariants) {
                    Long fvId = ((Number) fv.get("id")).longValue();
                    Long pcId = ((Number) fv.get("product_color_id")).longValue();
                    int fvStock = ((Number) fv.get("stock")).intValue();

                    List<Map<String, Object>> toVariants = jdbcTemplate.queryForList(
                            "SELECT id, stock FROM product_variants WHERE product_color_id = ? AND size_id = ?", pcId, toId);
                    if (!toVariants.isEmpty()) {
                        Long targetId = ((Number) toVariants.get(0).get("id")).longValue();
                        jdbcTemplate.update("UPDATE product_variants SET stock = stock + ? WHERE id = ?", fvStock, targetId);
                        try {
                            jdbcTemplate.update("UPDATE order_items SET variant_id = ? WHERE variant_id = ?", targetId, fvId);
                        } catch (Exception ignored) {}
                        try {
                            jdbcTemplate.update("UPDATE stock_import_items SET variant_id = ? WHERE variant_id = ?", targetId, fvId);
                        } catch (Exception ignored) {}
                        jdbcTemplate.update("DELETE FROM product_variants WHERE id = ?", fvId);
                    } else {
                        jdbcTemplate.update("UPDATE product_variants SET size_id = ? WHERE id = ?", toId, fvId);
                    }
                }
            }
            jdbcTemplate.update("DELETE FROM sizes WHERE id = ?", fromId);
            log.info("Successfully merged size {} into {} and removed {}", fromSizeName, toSizeName, fromSizeName);
        } catch (Exception e) {
            log.warn("Error merging size {} into {}: {}", fromSizeName, toSizeName, e.getMessage());
        }
    }

    private void syncLuxeProductsData() {
        try {
            jdbcTemplate.update("UPDATE product_images SET image_url = REPLACE(image_url, '/uploads/ivy/', '/uploads/products/') WHERE image_url LIKE '%/uploads/ivy/%'");
            jdbcTemplate.update("UPDATE product_images SET image_url = REPLACE(image_url, 'ivy/', 'products/') WHERE image_url LIKE '%ivy/%'");
            jdbcTemplate.update("UPDATE products SET brand = 'LUXE' WHERE brand LIKE '%IVY%'");
            jdbcTemplate.update("UPDATE banners SET image_url = REPLACE(image_url, '/uploads/ivy/', '/uploads/products/') WHERE image_url LIKE '%/uploads/ivy/%'");
            jdbcTemplate.update("UPDATE banners SET image_url = REPLACE(image_url, 'ivy/', 'products/') WHERE image_url LIKE '%ivy/%'");
        } catch (Exception e) {
            log.warn("Notice updating legacy image paths: {}", e.getMessage());
        }

        try (InputStream is = getClass().getResourceAsStream("/seed/luxe-products.json")) {
            if (is == null) return;
            JsonNode root = objectMapper.readTree(is);
            if (!root.isArray() || root.isEmpty()) return;

            Map<String, Long> categoryIdBySlug = new HashMap<>();
            List<Map<String, Object>> catRows = jdbcTemplate.queryForList("SELECT id, slug FROM categories");
            for (Map<String, Object> row : catRows) {
                String cSlug = (String) row.get("slug");
                Number cId = (Number) row.get("id");
                if (cSlug != null && cId != null) {
                    categoryIdBySlug.put(cSlug.toLowerCase(Locale.ROOT), cId.longValue());
                }
            }

            int syncedCount = 0;
            for (JsonNode pNode : root) {
                String slug = pNode.path("slug").asText();
                String desc = pNode.path("description").asText("");
                String catKey = pNode.path("categoryKey").asText("");
                String jsonMaterial = pNode.path("material").asText("").trim();
                String jsonCare = pNode.path("careInstructions").asText("").trim();

                String sku = pNode.path("sku").asText("");
                List<Map<String, Object>> prodRows = jdbcTemplate.queryForList(
                        "SELECT id, description, care_instructions FROM products WHERE slug = ? OR (sku_prefix IS NOT NULL AND UPPER(sku_prefix) = UPPER(?))",
                        slug, sku);
                if (prodRows.isEmpty()) continue;
                Long productId = ((Number) prodRows.get(0).get("id")).longValue();
                String currentDesc = (String) prodRows.get(0).get("description");
                String currentCare = (String) prodRows.get(0).get("care_instructions");

                String resolvedMaterial = !jsonMaterial.isEmpty()
                        ? jsonMaterial
                        : resolveSeedMaterial(slug, pNode.path("name").asText(""), catKey);
                String resolvedCare = !jsonCare.isEmpty()
                        ? jsonCare
                        : resolveSeedCareInstructions(resolvedMaterial);
                Long resolvedCatId = categoryIdBySlug.get(catKey.toLowerCase(Locale.ROOT));

                boolean needsStandardSync = currentCare == null
                        || currentCare.isBlank()
                        || !currentCare.contains("Nhiệt độ của bàn là tùy theo từng loại vải")
                        || currentDesc == null
                        || currentDesc.isBlank()
                        || currentDesc.contains("Thông tin người mẫu:")
                        || currentDesc.contains("* Lưu ý:")
                        || currentDesc.contains("Mẫu mặc size: L Lưu ý:")
                        || currentDesc.contains("Mẫu mặc size M Lưu ý:")
                        || currentDesc.contains("Metagent")
                        || currentDesc.contains("IVY moda");

                if (needsStandardSync) {
                    if (resolvedCatId != null) {
                        jdbcTemplate.update(
                                "UPDATE products SET description = ?, material = ?, care_instructions = ?, category_id = ? WHERE id = ?",
                                desc, resolvedMaterial, resolvedCare, resolvedCatId, productId
                        );
                    } else {
                        jdbcTemplate.update(
                                "UPDATE products SET description = ?, material = ?, care_instructions = ? WHERE id = ?",
                                desc, resolvedMaterial, resolvedCare, productId
                        );
                    }
                    syncedCount++;
                } else if (resolvedMaterial != null && !resolvedMaterial.isBlank()) {
                    jdbcTemplate.update(
                            "UPDATE products SET material = ? WHERE id = ? AND (material IS NULL OR TRIM(material) = '')",
                            resolvedMaterial, productId
                    );
                }

                JsonNode colorsNode = pNode.path("colors");
                if (colorsNode.isArray()) {
                    for (JsonNode cNode : colorsNode) {
                        String rawColor = cNode.path("name").asText("Mặc định").trim();
                        final String colorName = rawColor.endsWith(".") ? rawColor.substring(0, rawColor.length() - 1).trim() : rawColor;
                        JsonNode imagesNode = cNode.path("images");
                        if (!imagesNode.isArray() || imagesNode.isEmpty()) continue;

                        List<Long> pcIds = jdbcTemplate.queryForList(
                                "SELECT pc.id FROM product_colors pc " +
                                "JOIN colors c ON c.id = pc.color_id " +
                                "WHERE pc.product_id = ? AND (LOWER(c.name) = LOWER(?) OR LOWER(c.name) LIKE LOWER(?))",
                                Long.class, productId, colorName, colorName + "%");
                        if (pcIds.isEmpty()) continue;

                        for (Long pcId : pcIds) {
                            Integer imgCount = jdbcTemplate.queryForObject(
                                    "SELECT COUNT(*) FROM product_images WHERE product_color_id = ?", Integer.class, pcId);
                            if (imgCount != null && imgCount > 0) continue;
                            int sortOrder = 0;
                            for (JsonNode imgNode : imagesNode) {
                                String imgUrl = imgNode.asText();
                                jdbcTemplate.update(
                                        "INSERT INTO product_images (product_color_id, image_url, display_order, created_at, updated_at) " +
                                        "VALUES (?, ?, ?, NOW(), NOW())",
                                        pcId, imgUrl, sortOrder++);
                            }
                        }
                    }
                }
            }
            log.info("Synchronized {} LUXE products and images from luxe-products.json into database via JDBC.", syncedCount);
        } catch (Exception e) {
            log.warn("Notice in syncLuxeProductsData: {}", e.getMessage(), e);
        }
    }

    private List<Product> seedProductsFromLuxeJson(
            Map<String, Category> catMap,
            List<Size> defaultSizes
    ) {
        return seedProductsFromJsonResource("/seed/luxe-products.json", catMap, defaultSizes);
    }

    private List<Product> seedProductsFromJsonResource(
            String resourcePath,
            Map<String, Category> catMap,
            List<Size> defaultSizes
    ) {
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) {
                log.info("{} not found on classpath, skipping seed.", resourcePath);
                return List.of();
            }
            JsonNode root = objectMapper.readTree(is);
            if (!root.isArray() || root.isEmpty()) {
                return List.of();
            }

            Category defaultCategory = catMap.getOrDefault("dam-cong-so-nu",
                    catMap.values().stream().findFirst().orElse(null));

            List<Product> seeded = new ArrayList<>();
            for (JsonNode pNode : root) {
                String name = pNode.path("name").asText();
                String slug = pNode.path("slug").asText();
                String sku = pNode.path("sku").asText();
                String catKey = pNode.path("categoryKey").asText();
                String gender = pNode.path("gender").asText();
                BigDecimal basePrice = new BigDecimal(pNode.path("basePrice").asText("0"));
                int discount = pNode.path("discountPercent").asInt(0);
                boolean isNew = pNode.path("isNew").asBoolean(false);
                boolean isBestSeller = pNode.path("isBestSeller").asBoolean(false);
                String desc = pNode.path("description").asText("");

                if (productRepository.existsBySlug(slug)) {
                    productRepository.findBySlug(slug).ifPresent(seeded::add);
                    continue;
                }

                Category category = resolveSeedCategory(catKey, gender, slug, catMap, defaultCategory);

                String jsonMaterial = pNode.path("material").asText("").trim();
                String seedMaterial = !jsonMaterial.isEmpty()
                        ? jsonMaterial
                        : resolveSeedMaterial(slug, name, catKey);
                String jsonCare = pNode.path("careInstructions").asText("").trim();
                String seedCare = !jsonCare.isEmpty()
                        ? jsonCare
                        : resolveSeedCareInstructions(seedMaterial);
                String seedDesc = (desc != null && (desc.contains("<p") || desc.contains("<ul") || desc.contains("<div")))
                        ? desc
                        : formatDescriptionToHtml(desc, name);
                Product product = Product.builder()
                        .category(category)
                        .name(name)
                        .slug(slug)
                        .skuPrefix(sku)
                        .brand("LUXE")
                        .basePrice(basePrice)
                        .discountPercent(discount)
                        .isNew(isNew)
                        .isBestSeller(isBestSeller)
                        .isActive(true)
                        .material(seedMaterial)
                        .careInstructions(seedCare)
                        .description(seedDesc)
                        .build();

                BigDecimal costPrice = basePrice.multiply(new BigDecimal("0.50"));

                JsonNode colorsNode = pNode.path("colors");
                int colorIndex = 1;
                for (JsonNode cNode : colorsNode) {
                    String rawColor = cNode.path("name").asText("Mặc định").trim();
                    final String colorName = rawColor.endsWith(".") ? rawColor.substring(0, rawColor.length() - 1).trim() : rawColor;
                    final String hex = cNode.path("hex").asText("#111111");

                    Color color = colorRepository.findByNameIgnoreCase(colorName)
                            .orElseGet(() -> colorRepository.save(Color.builder().name(colorName).hexCode(hex).build()));

                    ProductColor pc = ProductColor.builder().color(color).isActive(true).build();

                    JsonNode imagesNode = cNode.path("images");
                    int imgOrder = 0;
                    for (JsonNode imgNode : imagesNode) {
                        pc.addImage(ProductImage.builder()
                                .imageUrl(imgNode.asText())
                                .displayOrder(imgOrder++)
                                .build());
                    }

                    JsonNode sizesNode = cNode.path("sizes");
                    if (sizesNode.isArray() && !sizesNode.isEmpty()) {
                        for (JsonNode sNode : sizesNode) {
                            String sName = sNode.path("name").asText("M").trim().toUpperCase(Locale.ROOT);
                            if ("M2".equals(sName) || "L2".equals(sName)) {
                                continue;
                            }
                            int stock = sNode.path("stock").asInt(10);
                            final String finalSizeName = sName;
                            Size size = sizeRepository.findByNameIgnoreCase(finalSizeName)
                                     .orElseGet(() -> sizeRepository.save(Size.builder().name(finalSizeName).sortOrder(5).build()));

                            pc.addVariant(ProductVariant.builder()
                                    .size(size)
                                    .sku(sku + "-C" + colorIndex + "-" + finalSizeName)
                                    .price(basePrice)
                                    .costPrice(costPrice)
                                    .stock(stock)
                                    .build());
                        }
                    } else {
                        for (Size s : defaultSizes) {
                            pc.addVariant(ProductVariant.builder()
                                    .size(s)
                                    .sku(sku + "-C" + colorIndex + "-" + s.getName())
                                    .price(basePrice)
                                    .costPrice(costPrice)
                                    .stock(10)
                                    .build());
                        }
                    }

                    product.addProductColor(pc);
                    colorIndex++;
                }

                seeded.add(productRepository.save(product));
            }

            log.info("Successfully seeded {} LUXE products into catalog.", seeded.size());
            return seeded;
        } catch (Exception e) {
            log.error("Failed to seed LUXE products from json", e);
            return List.of();
        }
    }

    private Category resolveSeedCategory(
            String catKey,
            String gender,
            String slug,
            Map<String, Category> catMap,
            Category defaultCategory
    ) {
        if (catMap.containsKey(catKey)) {
            return catMap.get(catKey);
        }
        String s = slug == null ? "" : slug.toLowerCase(Locale.ROOT);
        return switch (catKey == null ? "" : catKey) {
            case "dam" -> (s.contains("xoe") || s.contains("dam-a"))
                    ? catMap.getOrDefault("dam-xoe-nu", defaultCategory)
                    : catMap.getOrDefault("dam-cong-so-nu", defaultCategory);
            case "ao-nu" -> (s.contains("khoac") || s.contains("jacket") || s.contains("tweed"))
                    ? catMap.getOrDefault("ao-khoac-nu", defaultCategory)
                    : catMap.getOrDefault("ao-so-mi-nu", defaultCategory);
            case "quan-nu" -> {
                if (s.contains("chan-vay")) {
                    yield (s.contains("ren") || s.contains("xoe"))
                            ? catMap.getOrDefault("chan-vay-xoe-nu", defaultCategory)
                            : catMap.getOrDefault("chan-vay-a-nu", defaultCategory);
                }
                yield catMap.getOrDefault("quan-au-nu", defaultCategory);
            }
            case "ao-nam" -> s.contains("polo")
                    ? catMap.getOrDefault("ao-polo-nam", defaultCategory)
                    : catMap.getOrDefault("ao-so-mi-nam", defaultCategory);
            case "quan-nam" -> s.contains("short")
                    ? catMap.getOrDefault("quan-short-nam", defaultCategory)
                    : catMap.getOrDefault("quan-dai-nam", defaultCategory);
            default -> "nam".equalsIgnoreCase(gender)
                    ? catMap.getOrDefault("ao-so-mi-nam", defaultCategory)
                    : defaultCategory;
        };
    }

    private void seedHistoricalOrder(
            String orderCode, User user, Product product, int qty,
            OrderStatus status, PaymentMethod method, PaymentStatus payStatus,
            String voucherCode, BigDecimal discount, LocalDateTime createdAt
    ) {
        ProductColor pc = product.getProductColors().get(0);
        ProductVariant variant = pc.getVariants().get(1); // Size M
        BigDecimal unitPrice = product.getEffectivePrice();
        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(qty));

        Order order = Order.builder()
                .orderCode(orderCode)
                .user(user)
                .recipientName(user.getFullName())
                .recipientPhone(user.getPhone())
                .recipientEmail(user.getEmail())
                .shippingAddress("68 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh")
                .paymentMethod(method)
                .paymentStatus(payStatus)
                .status(status)
                .voucherCode(voucherCode)
                .build();

        order.addItem(OrderItem.builder()
                .variant(variant)
                .productId(product.getId())
                .productSlug(CatalogMapper.buildProductSlug(product))
                .productName(product.getName())
                .colorName(pc.getColor().getName())
                .sizeName(variant.getSize().getName())
                .sku(variant.getSku())
                .imageUrl(pc.getImages().get(0).getImageUrl())
                .quantity(qty)
                .unitPrice(unitPrice)
                .costPrice(variant.getCostPrice())
                .totalPrice(lineTotal)
                .build());

        order.recalculateTotals(new BigDecimal("30000"), discount);
        Order savedOrder = orderRepository.save(order);
        if (createdAt != null && savedOrder.getId() != null) {
            jdbcTemplate.update(
                    "UPDATE orders SET created_at = ?, updated_at = ? WHERE id = ?",
                    createdAt, createdAt, savedOrder.getId()
            );
        }
    }

    private String formatDescriptionToHtml(String raw, String productName) {
        if (raw == null || raw.isBlank()) {
            return "<p>" + productName + " mang phong cách thời trang thanh lịch, chất liệu cao cấp và tôn dáng hoàn hảo.</p>";
        }
        String text = raw.trim();

        // Tách 'Lưu ý:'
        String note = "";
        int noteIdx = text.toLowerCase(Locale.ROOT).indexOf("lưu ý:");
        if (noteIdx >= 0) {
            note = text.substring(noteIdx + 6).trim();
            text = text.substring(0, noteIdx).trim();
        }

        // Tách 'Thông tin mẫu:'
        String modelInfo = "";
        int modelIdx = text.toLowerCase(Locale.ROOT).indexOf("thông tin mẫu:");
        if (modelIdx >= 0) {
            modelInfo = text.substring(modelIdx + 14).trim();
            text = text.substring(0, modelIdx).trim();
        }

        StringBuilder html = new StringBuilder();

        // Tách gạch đầu dòng hoặc các tiêu chí
        if (text.contains(" - ") || text.startsWith("- ")) {
            String[] parts = text.split("(?:^|\\s+)-\\s+");
            List<String> validParts = new ArrayList<>();
            for (String part : parts) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    validParts.add(trimmed);
                }
            }
            if (!validParts.isEmpty()) {
                html.append("<p>").append(validParts.get(0)).append("</p>");
                if (validParts.size() > 1) {
                    html.append("<ul>");
                    for (int i = 1; i < validParts.size(); i++) {
                        html.append("<li>").append(validParts.get(i)).append("</li>");
                    }
                    html.append("</ul>");
                }
            }
        } else if (text.contains("Phom dáng:")) {
            int introEnd = text.indexOf("Phom dáng:");
            if (introEnd > 0) {
                html.append("<p>").append(text.substring(0, introEnd).trim()).append("</p>");
            }
            String specsText = text.substring(introEnd);
            String[] specs = specsText.split("(?=(?:Phom dáng|Chi tiết|Chất liệu|Màu sắc|Phù hợp):)");
            html.append("<ul>");
            for (String s : specs) {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) {
                    int colIdx = trimmed.indexOf(":");
                    if (colIdx > 0) {
                        html.append("<li><strong>")
                                .append(trimmed.substring(0, colIdx + 1))
                                .append("</strong> ")
                                .append(trimmed.substring(colIdx + 1).trim())
                                .append("</li>");
                    } else {
                        html.append("<li>").append(trimmed).append("</li>");
                    }
                }
            }
            html.append("</ul>");
        } else if (!text.isEmpty()) {
            html.append("<p>").append(text).append("</p>");
        } else {
            html.append("<p>").append(productName).append(" sở hữu thiết kế thời thượng, tôn dáng và mang lại sự tự tin cho người mặc.</p>");
        }

        if (!modelInfo.isEmpty()) {
            html.append("<p><strong>Thông tin người mẫu:</strong> ").append(modelInfo).append("</p>");
        }
        if (!note.isEmpty()) {
            html.append("<p><em>* Lưu ý: ").append(note).append("</em></p>");
        }

        return html.toString();
    }

    private String resolveSeedMaterial(String slug, String name, String catKey) {
        String s = (slug == null ? "" : slug.toLowerCase(Locale.ROOT));
        String n = (name == null ? "" : name.toLowerCase(Locale.ROOT));

        if (s.contains("lua-det-van") || n.contains("lụa dệt vân")) return "Lụa dệt vân";
        if (s.contains("to-lua") || n.contains("tơ lụa")) return "Tơ lụa cao cấp";
        if (s.contains("lua") || n.contains("lụa")) return "Lụa";
        if (s.contains("tweed") || n.contains("tweed")) return "Dạ Tweed";
        if (s.contains("da-long-cuu") || n.contains("dạ lông cừu") || s.contains("wool")) return "Dạ lông cừu";
        if (s.contains("ren-hai-lop") || n.contains("ren hai lớp") || s.contains("ren")) return "Ren 2 lớp";
        if (s.contains("tuysi-2-lop") || s.contains("2-lop-tuysi") || n.contains("2 lớp tuysi")) return "Tuysi 2 lớp";
        if (s.contains("tuytsi") || s.contains("tuysi") || n.contains("tuytsi") || n.contains("tuysi")) return "Tuytsi cao cấp";
        if (s.contains("denim") || n.contains("denim")) return "Denim Cotton";
        if (s.contains("len") || s.contains("knit") || n.contains("len")) return "Len dệt kim";
        if (s.contains("cool-air")) return "Thun Cool Air thoáng khí";
        if (s.contains("modal")) return "Sợi Modal tự nhiên";
        if (s.contains("chan-bong") || n.contains("chần bông")) return "Polyester chần bông giữ nhiệt";
        if (s.contains("flow-tex") || n.contains("flow tex")) return "Vải Flow-Tex co giãn nhẹ";
        if (s.contains("khaki") || s.contains("kaki")) return "Kaki Cotton";
        if (s.contains("cotton")) return "Cotton tự nhiên";
        if ("ao-khoac-nam".equalsIgnoreCase(catKey)) return "Kaki gió cao cấp";
        if ("ao-nam".equalsIgnoreCase(catKey)) return "Cotton pha sợi tự nhiên";
        return "Tuytsi cao cấp";
    }

    private String resolveSeedCareInstructions(String material) {
        return "<p>Chi tiết bảo quản sản phẩm :</p>\r\n\r\n"
                + "<p><strong>* Các sản phẩm thuộc dòng cao cấp (Senora) và áo khoác (dạ, tweed, lông, phao) chỉ giặt khô, tuyệt đối không giặt ướt.</strong></p>\r\n\r\n"
                + "<p>* Vải dệt kim: sau khi giặt sản phẩm phải được phơi ngang tránh bai giãn.</p>\r\n\r\n"
                + "<p>* Vải voan, lụa, chiffon nên giặt bằng tay.</p>\r\n\r\n"
                + "<p>* Vải thô, tuytsi, kaki không có phối hay trang trí đá cườm thì có thể giặt máy.</p>\r\n\r\n"
                + "<p>* Vải thô, tuytsi, kaki có phối màu tương phản hay trang trí voan, lụa, đá cườm thì cần giặt tay.</p>\r\n\r\n"
                + "<p>* Đồ Jeans nên hạn chế giặt bằng máy giặt vì sẽ làm phai màu jeans. Nếu giặt thì nên lộn trái sản phẩm khi giặt, đóng khuy, kéo khóa, không nên giặt chung cùng đồ sáng màu, tránh dính màu vào các sản phẩm khác.</p>\r\n\r\n"
                + "<p>* Các sản phẩm cần được giặt ngay không ngâm tránh bị loang màu, phân biệt màu và loại vải để tránh trường hợp vải phai. Không nên giặt sản phẩm với xà phòng có chất tẩy mạnh, nên giặt cùng xà phòng pha loãng.</p>\r\n\r\n"
                + "<p>* Các sản phẩm có thể giặt bằng máy thì chỉ nên để chế độ giặt nhẹ, vắt mức trung bình và nên phân các loại sản phẩm cùng màu và cùng loại vải khi giặt.</p>\r\n\r\n"
                + "<p>* Nên phơi sản phẩm tại chỗ thoáng mát, tránh ánh nắng trực tiếp sẽ dễ bị phai bạc màu, nên làm khô quần áo bằng cách phơi ở những điểm gió sẽ giữ màu vải tốt hơn.</p>\r\n\r\n"
                + "<p>* Những chất vải 100% cotton, không nên phơi sản phẩm bằng mắc áo mà nên vắt ngang sản phẩm lên dây phơi để tránh tình trạng rạn vải.</p>\r\n\r\n"
                + "<p>* Khi ủi sản phẩm bằng bàn là và sử dụng chế độ hơi nước sẽ làm cho sản phẩm dễ ủi phẳng, mát và không bị cháy, giữ màu sản phẩm được đẹp và bền lâu hơn. Nhiệt độ của bàn là tùy theo từng loại vải.</p>";
    }

    // ==================== CLOUD (POSTGRES PROFILE) COPYRIGHT-FREE SEEDING ====================

    private void runCloudSeedAndMigration() {
        purgeLegacyCloudDataIfPresent();

        User admin = ensureCloudUser("admin@luxe.vn", "admin123", "Quản Trị Viên LUXE", "0909888999",
                Gender.MALE, LocalDate.of(1995, 5, 20), Role.ADMIN);
        User customer1 = ensureCloudUser("khachhang@gmail.com", "123456", "Nguyễn Minh Anh", "0901234567",
                Gender.FEMALE, LocalDate.of(2000, 8, 15), Role.CUSTOMER);
        User customer2 = ensureCloudUser("tranthibao@gmail.com", "123456", "Trần Thị Bảo Ngọc", "0912345678",
                Gender.FEMALE, LocalDate.of(1998, 11, 2), Role.CUSTOMER);
        User customer3 = ensureCloudUser("lehoangnam@gmail.com", "123456", "Lê Hoàng Nam", "0987654321",
                Gender.MALE, LocalDate.of(1997, 3, 10), Role.CUSTOMER);

        if (customer1.getAddresses().isEmpty()) {
            customer1.addAddress(UserAddress.builder()
                    .user(customer1)
                    .recipientName("Nguyễn Minh Anh")
                    .phone("0901234567")
                    .province("TP. Hồ Chí Minh")
                    .district("Quận 1")
                    .ward("Phường Bến Nghé")
                    .streetAddress("68 Nguyễn Huệ")
                    .fullAddress("68 Nguyễn Huệ, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh")
                    .isDefault(true)
                    .build());
            userRepository.save(customer1);
        }

        if (customer2.getAddresses().isEmpty()) {
            customer2.addAddress(UserAddress.builder()
                    .user(customer2)
                    .recipientName("Trần Thị Bảo Ngọc")
                    .phone("0912345678")
                    .province("Thành phố Hà Nội")
                    .district("Quận Hoàn Kiếm")
                    .ward("Phường Tràng Tiền")
                    .streetAddress("25 Tràng Tiền")
                    .fullAddress("25 Tràng Tiền, Phường Tràng Tiền, Quận Hoàn Kiếm, Thành phố Hà Nội")
                    .isDefault(true)
                    .build());
            userRepository.save(customer2);
        }

        Map<String, Category> catMap = ensureCloudCategoryHierarchy();

        ensureCloudColor("Đen", "#111111");
        ensureCloudColor("Trắng", "#FFFFFF");
        ensureCloudColor("Kem Be", "#E8DCC8");
        ensureCloudColor("Xanh Navy", "#1B365D");
        ensureCloudColor("Đỏ Ruby", "#A61C1C");
        ensureCloudColor("Xám Nhạt", "#D1D5DB");

        Size sS = ensureCloudSize("S", 1);
        Size sM = ensureCloudSize("M", 2);
        Size sL = ensureCloudSize("L", 3);
        Size sXL = ensureCloudSize("XL", 4);
        List<Size> standardSizes = List.of(sS, sM, sL, sXL);

        List<Product> cloudProducts;
        if (productRepository.count() < 20) {
            cloudProducts = seedProductsFromJsonResource("/seed/cloud-products.json", catMap, standardSizes);
        } else {
            cloudProducts = productRepository.findAll();
        }

        seedCloudVouchersIfEmpty();
        seedStockImportsForAllProductsIfNeeded();

        if (!cloudProducts.isEmpty() && orderRepository.count() == 0) {
            Product p1 = cloudProducts.get(0);
            Product p2 = cloudProducts.size() > 1 ? cloudProducts.get(1) : p1;
            Product p3 = cloudProducts.size() > 4 ? cloudProducts.get(4) : p1;
            Product pMenShirt = cloudProducts.stream()
                    .filter(p -> p.getCategory() != null && "ao-so-mi-nam".equals(p.getCategory().getSlug()))
                    .findFirst()
                    .orElse(p1);
            Product pMenCoat = cloudProducts.stream()
                    .filter(p -> p.getCategory() != null && "ao-khoac-nam".equals(p.getCategory().getSlug()))
                    .findFirst()
                    .orElse(pMenShirt);

            seedHistoricalOrder("ORD-260715-9001", customer1, p1, 2, OrderStatus.COMPLETED, PaymentMethod.BANK_TRANSFER,
                    PaymentStatus.PAID, "LUXE10", new BigDecimal("150000"), LocalDateTime.now().minusMonths(3));
            seedHistoricalOrder("ORD-260818-9002", customer2, pMenShirt, 2, OrderStatus.COMPLETED, PaymentMethod.COD,
                    PaymentStatus.PAID, "WELCOME50", new BigDecimal("50000"), LocalDateTime.now().minusMonths(2));
            seedHistoricalOrder("ORD-260920-9003", customer3, pMenCoat, 1, OrderStatus.COMPLETED, PaymentMethod.BANK_TRANSFER,
                    PaymentStatus.PAID, null, BigDecimal.ZERO, LocalDateTime.now().minusMonths(1));
            seedHistoricalOrder("ORD-261025-9004", customer1, p2, 1, OrderStatus.SHIPPING, PaymentMethod.COD,
                    PaymentStatus.UNPAID, null, BigDecimal.ZERO, LocalDateTime.now().minusDays(3));
            seedHistoricalOrder("ORD-261028-9005", customer2, p3, 2, OrderStatus.PENDING, PaymentMethod.COD,
                    PaymentStatus.UNPAID, "WELCOME50", new BigDecimal("50000"), LocalDateTime.now().minusHours(5));

            if (reviewRepository.count() == 0) {
                reviewRepository.save(Review.builder()
                        .user(customer1).product(p1).rating(5)
                        .comment("Chất lụa chiffon mềm mịn và rất tôn dáng, mặc dự tiệc ai cũng khen sang! Sẽ tiếp tục ủng hộ LUXE.")
                        .adminReply("Cảm ơn chị Minh Anh đã tin chọn thiết kế của LUXE ạ!")
                        .isVisible(true).build());
                reviewRepository.save(Review.builder()
                        .user(customer2).product(p3).rating(5)
                        .comment("Áo sơ mi thêu hoa tỉ mỉ, vải mát và đứng phom, đóng gói hộp giấy rất chỉn chu.")
                        .isVisible(true).build());
                reviewRepository.save(Review.builder()
                        .user(customer3).product(pMenShirt).rating(5)
                        .comment("Sơ mi Oxford mặc thoáng, cổ đứng đẹp cả ngày đi làm, rất đáng tiền.")
                        .isVisible(true).build());
                reviewRepository.save(Review.builder()
                        .user(customer3).product(pMenCoat).rating(4)
                        .comment("Áo blazer cắt may vừa vặn phần vai, chất vải dày dặn lịch sự.")
                        .adminReply("LUXE cảm ơn anh Hoàng Nam đã phản hồi tích cực ạ!")
                        .isVisible(true).build());
            }

            if (wishlistRepository.count() == 0) {
                wishlistRepository.save(Wishlist.builder().user(customer1).product(p1).build());
                wishlistRepository.save(Wishlist.builder().user(customer1).product(p3).build());
            }
        }

        seedCloudBannersIfEmpty();
        seedCloudContactsIfEmpty();
        syncAddressesFromOrders();
        log.info("Cloud postgres seed & verification completed for {} products (admin={}).",
                productRepository.count(), admin.getEmail());
    }

    private void purgeLegacyCloudDataIfPresent() {
        try {
            Integer legacyProducts = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM products WHERE sku_prefix LIKE 'LX-%'", Integer.class);
            Integer legacyBanners = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM banners WHERE image_url LIKE '%/uploads/%'", Integer.class);

            if (legacyProducts != null && legacyProducts > 0) {
                log.info("Detected {} legacy LX-* products on cloud DB. Replacing with copyright-free CL-* catalog...", legacyProducts);
                jdbcTemplate.update("DELETE FROM order_items");
                jdbcTemplate.update("DELETE FROM orders");
                jdbcTemplate.update("DELETE FROM stock_import_items");
                jdbcTemplate.update("DELETE FROM stock_imports");
                jdbcTemplate.update("DELETE FROM cart_items");
                jdbcTemplate.update("DELETE FROM wishlists");
                jdbcTemplate.update("DELETE FROM reviews");
                jdbcTemplate.update("DELETE FROM product_images");
                jdbcTemplate.update("DELETE FROM product_variants");
                jdbcTemplate.update("DELETE FROM product_colors");
                jdbcTemplate.update("DELETE FROM products");
                jdbcTemplate.update("DELETE FROM banners");
                jdbcTemplate.update("DELETE FROM contact_messages");
            } else if (legacyBanners != null && legacyBanners > 0) {
                jdbcTemplate.update("DELETE FROM banners WHERE image_url LIKE '%/uploads/%'");
            }
        } catch (Exception e) {
            log.warn("Notice in purgeLegacyCloudDataIfPresent: {}", e.getMessage());
        }
    }

    private User ensureCloudUser(
            String email, String rawPassword, String fullName, String phone,
            Gender gender, LocalDate dob, Role role
    ) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() ->
                userRepository.save(User.builder()
                        .email(email)
                        .password(passwordEncoder.encode(rawPassword))
                        .fullName(fullName)
                        .phone(phone)
                        .gender(gender)
                        .dateOfBirth(dob)
                        .role(role)
                        .status(UserStatus.ACTIVE)
                        .build()));
    }

    private Category ensureCloudCategory(Category parent, String name, String slug, String description) {
        return categoryRepository.findBySlug(slug).orElseGet(() ->
                categoryRepository.save(Category.builder()
                        .parent(parent)
                        .name(name)
                        .slug(slug)
                        .description(description)
                        .isActive(true)
                        .build()));
    }

    private Map<String, Category> ensureCloudCategoryHierarchy() {
        Category catNu = ensureCloudCategory(null, "Thời trang Nữ", "nu",
                "Bộ sưu tập thời trang công sở & dạo phố cao cấp dành cho phái đẹp");
        Category catNam = ensureCloudCategory(null, "Thời trang Nam", "nam",
                "Trang phục lịch lãm, hiện đại dành cho quý ông");

        Category catAoNu = ensureCloudCategory(catNu, "Áo Nữ", "ao-nu", "Áo sơ mi, áo khoác phái đẹp");
        Category catDamNu = ensureCloudCategory(catNu, "Đầm", "dam-nu", "Đầm chữ A, đầm công sở thanh lịch");
        Category catQuanNu = ensureCloudCategory(catNu, "Quần Nữ", "quan-nu", "Quần âu thanh lịch");
        Category catChanVayNu = ensureCloudCategory(catNu, "Chân Váy", "chan-vay-nu", "Chân váy chữ A, chân váy xòe");

        Category catSoMiNu = ensureCloudCategory(catAoNu, "Áo sơ mi", "ao-so-mi-nu", "Áo sơ mi lụa, sơ mi công sở");
        Category catKhoacNu = ensureCloudCategory(catAoNu, "Áo khoác", "ao-khoac-nu", "Áo khoác dạ, blazer và bomber");
        Category catDamXoeNu = ensureCloudCategory(catDamNu, "Đầm chữ A", "dam-xoe-nu", "Đầm chữ A xếp ly, dáng xòe bay bổng");
        Category catDamCongSoNu = ensureCloudCategory(catDamNu, "Đầm công sở", "dam-cong-so-nu", "Đầm công sở thanh lịch, sang trọng");
        Category catQuanAuNu = ensureCloudCategory(catQuanNu, "Quần âu", "quan-au-nu", "Quần âu cạp cao, quần suông tôn dáng");
        Category catChanVayANu = ensureCloudCategory(catChanVayNu, "Chân váy chữ A", "chan-vay-a-nu", "Chân váy chữ A trẻ trung");
        Category catChanVayXoeNu = ensureCloudCategory(catChanVayNu, "Chân váy xòe", "chan-vay-xoe-nu", "Chân váy xếp ly dáng dài bồng bềnh");

        Category catAoNam = ensureCloudCategory(catNam, "Áo Nam", "ao-nam", "Áo sơ mi, áo polo và áo khoác nam");
        Category catQuanNam = ensureCloudCategory(catNam, "Quần Nam", "quan-nam", "Quần dài và quần short chuẩn phom");

        Category catPoloNam = ensureCloudCategory(catAoNam, "Áo polo", "ao-polo-nam", "Áo polo pique cotton, áo dệt kim");
        Category catSoMiNam = ensureCloudCategory(catAoNam, "Áo sơ mi", "ao-so-mi-nam", "Áo sơ mi Oxford, sợi tre và flannel");
        Category catKhoacNam = ensureCloudCategory(catAoNam, "Áo khoác", "ao-khoac-nam", "Áo vest blazer, overcoat và jacket");
        Category catQuanDaiNam = ensureCloudCategory(catQuanNam, "Quần dài", "quan-dai-nam", "Quần âu slim fit và quần chinos");
        Category catQuanShortNam = ensureCloudCategory(catQuanNam, "Quần short", "quan-short-nam", "Quần short cotton và denim năng động");

        return Map.ofEntries(
                Map.entry("ao-so-mi-nu", catSoMiNu),
                Map.entry("ao-khoac-nu", catKhoacNu),
                Map.entry("dam-xoe-nu", catDamXoeNu),
                Map.entry("dam-cong-so-nu", catDamCongSoNu),
                Map.entry("quan-au-nu", catQuanAuNu),
                Map.entry("chan-vay-a-nu", catChanVayANu),
                Map.entry("chan-vay-xoe-nu", catChanVayXoeNu),
                Map.entry("ao-so-mi-nam", catSoMiNam),
                Map.entry("ao-polo-nam", catPoloNam),
                Map.entry("ao-khoac-nam", catKhoacNam),
                Map.entry("quan-dai-nam", catQuanDaiNam),
                Map.entry("quan-short-nam", catQuanShortNam)
        );
    }

    private Color ensureCloudColor(String name, String hex) {
        return colorRepository.findByNameIgnoreCase(name).orElseGet(() ->
                colorRepository.save(Color.builder().name(name).hexCode(hex).build()));
    }

    private Size ensureCloudSize(String name, int sortOrder) {
        return sizeRepository.findByNameIgnoreCase(name).orElseGet(() ->
                sizeRepository.save(Size.builder().name(name).sortOrder(sortOrder).build()));
    }

    private void seedCloudVouchersIfEmpty() {
        if (voucherRepository.count() > 0) {
            return;
        }
        voucherRepository.save(Voucher.builder()
                .code("WELCOME50")
                .name("Chào bạn mới giảm 50.000đ")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("50000"))
                .minOrderValue(new BigDecimal("300000"))
                .startDate(LocalDateTime.now().minusMonths(1))
                .endDate(LocalDateTime.now().plusMonths(3))
                .usageLimit(200)
                .usedCount(14)
                .status(VoucherStatus.ACTIVE)
                .build());

        voucherRepository.save(Voucher.builder()
                .code("LUXE10")
                .name("Ưu đãi 10% tối đa 150.000đ")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("10"))
                .minOrderValue(new BigDecimal("600000"))
                .maxDiscountAmount(new BigDecimal("150000"))
                .startDate(LocalDateTime.now().minusDays(15))
                .endDate(LocalDateTime.now().plusMonths(2))
                .usageLimit(100)
                .usedCount(28)
                .status(VoucherStatus.ACTIVE)
                .build());

        voucherRepository.save(Voucher.builder()
                .code("VIP200")
                .name("Đặc quyền đơn từ 2 triệu giảm 200.000đ")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("200000"))
                .minOrderValue(new BigDecimal("2000000"))
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().plusMonths(2))
                .usageLimit(50)
                .usedCount(7)
                .status(VoucherStatus.ACTIVE)
                .build());

        voucherRepository.save(Voucher.builder()
                .code("BLACKFRIDAY20")
                .name("Siêu hội cuối năm giảm 20%")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("20"))
                .minOrderValue(new BigDecimal("1000000"))
                .maxDiscountAmount(new BigDecimal("300000"))
                .startDate(LocalDateTime.now().plusDays(10))
                .endDate(LocalDateTime.now().plusMonths(2))
                .usageLimit(150)
                .usedCount(0)
                .status(VoucherStatus.SCHEDULED)
                .build());
    }

    private void seedCloudBannersIfEmpty() {
        if (bannerRepository.count() > 0) {
            return;
        }

        bannerRepository.save(Banner.builder()
                .title("BỘ SƯU TẬP THỜI TRANG NỮ")
                .subtitle("Thanh lịch, tối giản và cuốn hút trong từng đường nét")
                .imageUrl("/client/img/banner-1.jpg")
                .targetUrl("/danh-muc/nu")
                .position(BannerPosition.HERO)
                .sortOrder(1)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("XU HƯỚNG THỜI TRANG NAM")
                .subtitle("Phong cách tailoring lịch lãm, bản lĩnh phái mạnh")
                .imageUrl("/client/img/banner-2.jpg")
                .targetUrl("/danh-muc/nam")
                .position(BannerPosition.HERO)
                .sortOrder(2)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("ĐẦM")
                .subtitle("BST Đầm xòe & đầm công sở thanh lịch")
                .imageUrl("https://images.unsplash.com/photo-1595777457583-95e059d581b8?auto=format&fit=crop&w=900&h=1200&q=85")
                .targetUrl("/danh-muc/dam-nu")
                .position(BannerPosition.FEATURED)
                .sortOrder(1)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("ÁO NỮ")
                .subtitle("Sơ mi & áo kiểu tinh tế, hiện đại")
                .imageUrl("https://images.unsplash.com/photo-1564257631407-4deb1f99d992?auto=format&fit=crop&w=900&h=1200&q=85")
                .targetUrl("/danh-muc/ao-nu")
                .position(BannerPosition.FEATURED)
                .sortOrder(2)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("ÁO NAM")
                .subtitle("Polo, sơ mi & blazer chuẩn phom lịch lãm")
                .imageUrl("https://images.unsplash.com/photo-1617137984095-74e4e5e3613f?auto=format&fit=crop&w=900&h=1200&q=85")
                .targetUrl("/danh-muc/ao-nam")
                .position(BannerPosition.FEATURED)
                .sortOrder(3)
                .isActive(true)
                .build());

        bannerRepository.save(Banner.builder()
                .title("SẢN PHẨM SALE")
                .subtitle("Ưu đãi đặc biệt giảm đến 25%")
                .imageUrl("https://images.unsplash.com/photo-1558769132-cb1aea458c5e?auto=format&fit=crop&w=900&h=1200&q=85")
                .targetUrl("/danh-muc/sale")
                .position(BannerPosition.FEATURED)
                .sortOrder(4)
                .isActive(true)
                .build());

        log.info("Initialized copyright-free cloud banners (2 HERO, 4 FEATURED).");
    }

    private void seedCloudContactsIfEmpty() {
        if (contactMessageRepository.count() > 0) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        ContactMessage c1 = ContactMessage.builder()
                .fullName("Nguyễn Minh Anh")
                .email("khachhang@gmail.com")
                .phone("0901234567")
                .subject("Tư vấn chọn size & sản phẩm")
                .message("Chào LUXE, mình cao 1m62 nặng 51kg, số đo vòng eo 67cm thì mặc mẫu Đầm Xòe Dáng Dài Ruby Elegance (CL-W001) size S hay size M sẽ vừa đẹp ạ?")
                .build();
        c1.reply("Chào Minh Anh, với chiều cao 1m62, cân nặng 51kg và vòng eo 67cm thì bạn chọn size M của mẫu Đầm Xòe Dáng Dài Ruby Elegance (CL-W001) sẽ ôm nhẹ phần eo vừa vặn và thoải mái nhất khi di chuyển nhé!");
        c1 = contactMessageRepository.save(c1);
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ?, replied_at = ? WHERE id = ?",
                now.minusDays(8).withHour(10).withMinute(15),
                now.minusDays(8).withHour(11).withMinute(5),
                now.minusDays(8).withHour(11).withMinute(5),
                c1.getId()
        );

        ContactMessage c2 = ContactMessage.builder()
                .fullName("Lê Hoàng Nam")
                .email("lehoangnam@gmail.com")
                .phone("0987654321")
                .subject("Đổi trả & Bảo hành")
                .message("Mình vừa nhận mẫu Áo Khoác Dạ Nam Overcoat Dáng Dài (CL-M007) màu Nâu Camel rất ưng phom. Shop cho mình hỏi mẫu này giặt hấp ở tiệm hay tự giặt tay ở nhà được không ạ?")
                .build();
        c2.reply("Cảm ơn Hoàng Nam đã tin chọn LUXE! Đối với dòng Áo Khoác Dạ Overcoat pha Cashmere (CL-M007), bạn nên giặt khô (Dry Clean) tại tiệm chuyên nghiệp để giữ nguyên bề mặt dạ và phom vai áo bền đẹp lâu dài nhé.");
        c2 = contactMessageRepository.save(c2);
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ?, replied_at = ? WHERE id = ?",
                now.minusDays(5).withHour(14).withMinute(30),
                now.minusDays(5).withHour(15).withMinute(12),
                now.minusDays(5).withHour(15).withMinute(12),
                c2.getId()
        );

        ContactMessage c3 = ContactMessage.builder()
                .fullName("Trần Thị Bảo Ngọc")
                .email("tranthibao@gmail.com")
                .phone("0912345678")
                .subject("Hỗ trợ đơn hàng")
                .message("Shop kiểm tra giúp mình đơn hàng giao về 25 Tràng Tiền, Quận Hoàn Kiếm, Hà Nội dự kiến hôm nào nhận được hàng vậy ạ? Mình cần kịp diện đi họp đầu tuần tới.")
                .build();
        c3.reply("Chào Bảo Ngọc, đơn hàng của bạn đã được bàn giao cho đơn vị chuyển phát nhanh và dự kiến giao tới địa chỉ Tràng Tiền, Hà Nội trong vòng 2 - 3 ngày làm việc. Bạn có thể theo dõi trực tiếp tại mục Tra cứu đơn hàng nhé!");
        c3 = contactMessageRepository.save(c3);
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ?, replied_at = ? WHERE id = ?",
                now.minusDays(3).withHour(9).withMinute(20),
                now.minusDays(3).withHour(9).withMinute(55),
                now.minusDays(3).withHour(9).withMinute(55),
                c3.getId()
        );

        ContactMessage c4 = contactMessageRepository.save(ContactMessage.builder()
                .fullName("Phạm Thu Hà")
                .email("phamthuha.work@gmail.com")
                .phone("0938112233")
                .subject("Tư vấn chọn size & sản phẩm")
                .message("Cho mình hỏi mẫu Áo Vest Blazer Công Sở Chiết Eo (CL-W008) màu Đen Navy hiện còn sẵn size S không ạ? Mình cao 1m60 nặng 47kg mặc khoác ngoài sơ mi có bị kích vai không shop?")
                .build());
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ? WHERE id = ?",
                now.minusDays(1).withHour(19).withMinute(40),
                now.minusDays(1).withHour(19).withMinute(40),
                c4.getId()
        );

        ContactMessage c5 = contactMessageRepository.save(ContactMessage.builder()
                .fullName("Đặng Quốc Khánh")
                .email("quockhanh.dang@gmail.com")
                .phone("0974556677")
                .subject("Đổi trả & Bảo hành")
                .message("Mình mới nhận Áo Polo Nam Pique Cotton Cổ Bẻ (CL-M001) màu Xanh Ngọc size M chiều qua nhưng mặc hơi ôm phần vai, áo còn nguyên tag chưa giặt. Nhờ CSKH hướng dẫn mình thủ tục đổi sang size L nhé!")
                .build());
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ? WHERE id = ?",
                now.minusHours(9),
                now.minusHours(9),
                c5.getId()
        );

        ContactMessage c6 = contactMessageRepository.save(ContactMessage.builder()
                .fullName("Võ Ngọc Lan")
                .email("ngoclan.vo@gmail.com")
                .phone("0919887766")
                .subject("Hợp tác & Góp ý")
                .message("Mình rất thích chất vải của mẫu Áo Sơ Mi Trắng Thêu Hoa Tinh Tế (CL-W005) vừa mua tuần trước, mặc đi làm mát và đứng phom. Hy vọng BST tới LUXE ra thêm tông hồng phấn cho dòng sơ mi thêu này ạ!")
                .build());
        jdbcTemplate.update(
                "UPDATE contact_messages SET created_at = ?, updated_at = ? WHERE id = ?",
                now.minusHours(3),
                now.minusHours(3),
                c6.getId()
        );

        log.info("Initialized 6 cloud sample customer contact messages (3 REPLIED, 3 NEW).");
    }

    private record ColumnLengthSpec(String table, String column, int length) {
    }

    private static final List<ColumnLengthSpec> TARGET_VARCHAR_SPECS = List.of(
            // 1. users
            new ColumnLengthSpec("users", "email", 100),
            new ColumnLengthSpec("users", "password", 60),
            new ColumnLengthSpec("users", "full_name", 50),
            new ColumnLengthSpec("users", "phone", 10),
            new ColumnLengthSpec("users", "gender", 10),
            new ColumnLengthSpec("users", "avatar_url", 255),
            new ColumnLengthSpec("users", "role", 10),
            new ColumnLengthSpec("users", "status", 10),
            // 2. user_addresses
            new ColumnLengthSpec("user_addresses", "recipient_name", 50),
            new ColumnLengthSpec("user_addresses", "phone", 10),
            new ColumnLengthSpec("user_addresses", "province", 30),
            new ColumnLengthSpec("user_addresses", "district", 40),
            new ColumnLengthSpec("user_addresses", "ward", 40),
            new ColumnLengthSpec("user_addresses", "street_address", 120),
            new ColumnLengthSpec("user_addresses", "full_address", 250),
            // 3. notifications
            new ColumnLengthSpec("notifications", "title", 80),
            new ColumnLengthSpec("notifications", "message", 255),
            new ColumnLengthSpec("notifications", "type", 20),
            new ColumnLengthSpec("notifications", "order_code", 25),
            // 4. categories
            new ColumnLengthSpec("categories", "name", 50),
            new ColumnLengthSpec("categories", "slug", 60),
            new ColumnLengthSpec("categories", "description", 200),
            // 5. colors
            new ColumnLengthSpec("colors", "name", 30),
            new ColumnLengthSpec("colors", "hex_code", 7),
            // 6. sizes
            new ColumnLengthSpec("sizes", "name", 10),
            // 7. products
            new ColumnLengthSpec("products", "name", 80),
            new ColumnLengthSpec("products", "slug", 90),
            new ColumnLengthSpec("products", "sku_prefix", 20),
            new ColumnLengthSpec("products", "brand", 30),
            new ColumnLengthSpec("products", "material", 100),
            // 9. product_images
            new ColumnLengthSpec("product_images", "image_url", 255),
            // 10. product_variants
            new ColumnLengthSpec("product_variants", "sku", 35),
            // 11. stock_imports
            new ColumnLengthSpec("stock_imports", "import_code", 20),
            new ColumnLengthSpec("stock_imports", "supplier_name", 100),
            new ColumnLengthSpec("stock_imports", "note", 300),
            new ColumnLengthSpec("stock_imports", "created_by_email", 100),
            // 15. orders
            new ColumnLengthSpec("orders", "order_code", 25),
            new ColumnLengthSpec("orders", "recipient_name", 50),
            new ColumnLengthSpec("orders", "recipient_phone", 10),
            new ColumnLengthSpec("orders", "recipient_email", 100),
            new ColumnLengthSpec("orders", "shipping_address", 250),
            new ColumnLengthSpec("orders", "payment_method", 15),
            new ColumnLengthSpec("orders", "payment_status", 10),
            new ColumnLengthSpec("orders", "voucher_code", 20),
            new ColumnLengthSpec("orders", "status", 15),
            new ColumnLengthSpec("orders", "note", 300),
            new ColumnLengthSpec("orders", "cancel_reason", 300),
            // 16. order_items
            new ColumnLengthSpec("order_items", "product_slug", 115),
            new ColumnLengthSpec("order_items", "product_name", 80),
            new ColumnLengthSpec("order_items", "color_name", 30),
            new ColumnLengthSpec("order_items", "size_name", 10),
            new ColumnLengthSpec("order_items", "sku", 35),
            new ColumnLengthSpec("order_items", "image_url", 255),
            // 17. vouchers
            new ColumnLengthSpec("vouchers", "code", 20),
            new ColumnLengthSpec("vouchers", "name", 80),
            new ColumnLengthSpec("vouchers", "discount_type", 15),
            new ColumnLengthSpec("vouchers", "status", 15),
            // 18. reviews
            new ColumnLengthSpec("reviews", "comment", 500),
            new ColumnLengthSpec("reviews", "admin_reply", 500),
            // 20. banners
            new ColumnLengthSpec("banners", "title", 60),
            new ColumnLengthSpec("banners", "subtitle", 150),
            new ColumnLengthSpec("banners", "image_url", 255),
            new ColumnLengthSpec("banners", "target_url", 150),
            new ColumnLengthSpec("banners", "position", 10),
            // 21. contact_messages
            new ColumnLengthSpec("contact_messages", "full_name", 50),
            new ColumnLengthSpec("contact_messages", "email", 100),
            new ColumnLengthSpec("contact_messages", "phone", 10),
            new ColumnLengthSpec("contact_messages", "subject", 100),
            new ColumnLengthSpec("contact_messages", "message", 1000),
            new ColumnLengthSpec("contact_messages", "status", 10),
            new ColumnLengthSpec("contact_messages", "admin_reply", 1000)
    );

    private record NumericColumnSpec(String table, String column, int precision, int scale) {
    }

    private static final List<NumericColumnSpec> TARGET_NUMERIC_SPECS = List.of(
            // products & product_variants
            new NumericColumnSpec("products", "base_price", 9, 0),
            new NumericColumnSpec("product_variants", "price", 9, 0),
            new NumericColumnSpec("product_variants", "cost_price", 9, 0),
            // vouchers
            new NumericColumnSpec("vouchers", "discount_value", 9, 0),
            new NumericColumnSpec("vouchers", "min_order_value", 9, 0),
            new NumericColumnSpec("vouchers", "max_discount_amount", 9, 0),
            // order_items & orders
            new NumericColumnSpec("order_items", "unit_price", 9, 0),
            new NumericColumnSpec("order_items", "cost_price", 9, 0),
            new NumericColumnSpec("order_items", "total_price", 11, 0),
            new NumericColumnSpec("orders", "shipping_fee", 7, 0),
            new NumericColumnSpec("orders", "subtotal", 12, 0),
            new NumericColumnSpec("orders", "discount_amount", 12, 0),
            new NumericColumnSpec("orders", "total_amount", 12, 0),
            // stock_import_items & stock_imports
            new NumericColumnSpec("stock_import_items", "unit_cost", 9, 0),
            new NumericColumnSpec("stock_import_items", "subtotal", 13, 0),
            new NumericColumnSpec("stock_imports", "total_cost", 14, 0)
    );

    @EventListener(ApplicationReadyEvent.class)
    public void syncColumnLengthsOnStartup() {
        try {
            Map<String, Integer> currentLengths = new HashMap<>();
            Map<String, String> currentNumerics = new HashMap<>();
            jdbcTemplate.query(
                    "SELECT LOWER(table_name), LOWER(column_name), LOWER(data_type), " +
                    "character_maximum_length, numeric_precision, numeric_scale " +
                    "FROM information_schema.columns",
                    rs -> {
                        String key = rs.getString(1) + "." + rs.getString(2);
                        String dataType = rs.getString(3);
                        Number maxLen = (Number) rs.getObject(4);
                        Number numPrec = (Number) rs.getObject(5);
                        Number numScale = (Number) rs.getObject(6);
                        int normalized = (maxLen == null || "text".equals(dataType) || "character large object".equals(dataType))
                                ? -1
                                : maxLen.intValue();
                        currentLengths.put(key, normalized);
                        if (numPrec != null && numScale != null) {
                            currentNumerics.put(key, numPrec.intValue() + "," + numScale.intValue());
                        }
                    }
            );

            int alteredCount = 0;
            for (ColumnLengthSpec spec : TARGET_VARCHAR_SPECS) {
                String key = spec.table() + "." + spec.column();
                Integer current = currentLengths.get(key);
                if (current == null || current == spec.length()) {
                    continue;
                }
                try {
                    Integer maxExisting = jdbcTemplate.queryForObject(
                            "SELECT COALESCE(MAX(CHAR_LENGTH(" + spec.column() + ")), 0) FROM " + spec.table(),
                            Integer.class
                    );
                    if (maxExisting != null && maxExisting > spec.length()) {
                        jdbcTemplate.update(
                                "UPDATE " + spec.table() + " SET " + spec.column() + " = SUBSTRING(" + spec.column() + ", 1, ?) " +
                                "WHERE CHAR_LENGTH(" + spec.column() + ") > ?",
                                spec.length(), spec.length()
                        );
                    }
                    jdbcTemplate.execute(
                            "ALTER TABLE " + spec.table() + " ALTER COLUMN " + spec.column() + " SET DATA TYPE VARCHAR(" + spec.length() + ")"
                    );
                    alteredCount++;
                } catch (Exception colEx) {
                    log.warn("Notice altering column {}.{}: {}", spec.table(), spec.column(), colEx.getMessage());
                }
            }

            int alteredNumericCount = 0;
            for (NumericColumnSpec nSpec : TARGET_NUMERIC_SPECS) {
                String key = nSpec.table() + "." + nSpec.column();
                String current = currentNumerics.get(key);
                String target = nSpec.precision() + "," + nSpec.scale();
                if (current == null || target.equals(current)) {
                    continue;
                }
                try {
                    jdbcTemplate.update(
                            "UPDATE " + nSpec.table() + " SET " + nSpec.column() + " = ROUND(" + nSpec.column() + ", " + nSpec.scale() + ") " +
                            "WHERE " + nSpec.column() + " IS NOT NULL AND " + nSpec.column() + " <> ROUND(" + nSpec.column() + ", " + nSpec.scale() + ")"
                    );
                    jdbcTemplate.execute(
                            "ALTER TABLE " + nSpec.table() + " ALTER COLUMN " + nSpec.column() +
                            " SET DATA TYPE NUMERIC(" + nSpec.precision() + "," + nSpec.scale() + ")"
                    );
                    alteredNumericCount++;
                } catch (Exception numEx) {
                    log.warn("Notice altering numeric column {}.{}: {}", nSpec.table(), nSpec.column(), numEx.getMessage());
                }
            }

            if (alteredCount > 0 || alteredNumericCount > 0) {
                log.info("Synchronized {} VARCHAR and {} NUMERIC columns to Vietnamese domain constraints.",
                        alteredCount, alteredNumericCount);
            }
        } catch (Exception ex) {
            log.warn("Notice checking column lengths on startup: {}", ex.getMessage());
        }
    }
}
