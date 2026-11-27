package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Color;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductImage;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.Size;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.domain.entity.StockImportItem;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.CartItemRepository;
import com.fashionshop.be.repository.CategoryRepository;
import com.fashionshop.be.repository.ColorRepository;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ProductColorRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.ReviewRepository;
import com.fashionshop.be.repository.SizeRepository;
import com.fashionshop.be.repository.StockImportItemRepository;
import com.fashionshop.be.repository.StockImportRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CatalogService {

    private final CategoryRepository categoryRepository;
    private final ColorRepository colorRepository;
    private final SizeRepository sizeRepository;
    private final ProductRepository productRepository;
    private final ProductColorRepository productColorRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ReviewRepository reviewRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockImportRepository stockImportRepository;
    private final StockImportItemRepository stockImportItemRepository;
    private final CartItemRepository cartItemRepository;
    private final ColorHexResolver colorHexResolver;
    private final CatalogMapper catalogMapper;
    private final ReviewService reviewService;
    private final VoucherQueryService voucherQueryService;
    private final SecurityUtils securityUtils;

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getCategoryTree() {
        return categoryRepository.findByParentIsNullOrderByIdAsc()
                .stream()
                .filter(Category::isActive)
                .map(catalogMapper::toCategoryTreeDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getAllCategoriesFlat() {
        return categoryRepository.findAllByOrderByIdAsc()
                .stream()
                .map(catalogMapper::toCategoryFlatDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ColorDto> getAllColors() {
        return colorRepository.findAllByOrderByIdAsc().stream()
                .map(c -> CatalogDtos.ColorDto.builder().id(c.getId()).name(c.getName()).hexCode(c.getHexCode()).build())
                .toList();
    }

    @Transactional
    public CatalogDtos.ColorDto createColor(CatalogDtos.ColorDto dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            throw new BusinessException(ErrorCode.COLOR_NAME_EMPTY);
        }
        String trimmed = dto.getName().trim();
        if (colorRepository.findByNameIgnoreCase(trimmed).isPresent()) {
            throw new BusinessException(ErrorCode.COLOR_ALREADY_EXISTS);
        }
        String hex = (dto.getHexCode() != null && !dto.getHexCode().isBlank())
                ? dto.getHexCode().trim()
                : colorHexResolver.resolveColorHex(trimmed);

        Color color = colorRepository.save(Color.builder()
                .name(trimmed)
                .hexCode(hex)
                .build());
        return CatalogDtos.ColorDto.builder().id(color.getId()).name(color.getName()).hexCode(color.getHexCode()).build();
    }

    @Transactional
    public CatalogDtos.ColorDto updateColor(Long id, CatalogDtos.ColorDto dto) {
        Color color = colorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.COLOR_NOT_FOUND));

        if (dto.getName() != null && !dto.getName().isBlank()) {
            String trimmed = dto.getName().trim();
            colorRepository.findByNameIgnoreCase(trimmed)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(id)) {
                            throw new BusinessException(ErrorCode.COLOR_ALREADY_EXISTS);
                        }
                    });
            color.setName(trimmed);
        }

        if (dto.getHexCode() != null && !dto.getHexCode().isBlank()) {
            color.setHexCode(dto.getHexCode().trim());
        }

        Color updated = colorRepository.save(color);
        return CatalogDtos.ColorDto.builder().id(updated.getId()).name(updated.getName()).hexCode(updated.getHexCode()).build();
    }

    @Transactional
    public void deleteColor(Long id) {
        Color color = colorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.COLOR_NOT_FOUND));
        if (productColorRepository.existsByColorId(id)) {
            throw new BusinessException(ErrorCode.COLOR_IN_USE);
        }
        colorRepository.delete(color);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.SizeDto> getAllSizes() {
        return sizeRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(s -> CatalogDtos.SizeDto.builder().id(s.getId()).name(s.getName()).sortOrder(s.getSortOrder()).build())
                .toList();
    }

    @Transactional
    public CatalogDtos.SizeDto createSize(CatalogDtos.SizeDto dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            throw new BusinessException(ErrorCode.SIZE_NAME_EMPTY);
        }
        String trimmed = dto.getName().trim().toUpperCase(Locale.ROOT);
        if (sizeRepository.findByNameIgnoreCase(trimmed).isPresent()) {
            throw new BusinessException(ErrorCode.SIZE_ALREADY_EXISTS);
        }
        int order = dto.getSortOrder() > 0 ? dto.getSortOrder() : 10;
        Size size = sizeRepository.save(Size.builder().name(trimmed).sortOrder(order).build());
        return CatalogDtos.SizeDto.builder().id(size.getId()).name(size.getName()).sortOrder(size.getSortOrder()).build();
    }

    @Transactional
    public CatalogDtos.SizeDto updateSize(Long id, CatalogDtos.SizeDto dto) {
        Size size = sizeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.SIZE_NOT_FOUND));

        if (dto.getName() != null && !dto.getName().isBlank()) {
            String trimmed = dto.getName().trim().toUpperCase(Locale.ROOT);
            sizeRepository.findByNameIgnoreCase(trimmed)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(id)) {
                            throw new BusinessException(ErrorCode.SIZE_ALREADY_EXISTS);
                        }
                    });
            size.setName(trimmed);
        }
        if (dto.getSortOrder() > 0) {
            size.setSortOrder(dto.getSortOrder());
        }

        Size updated = sizeRepository.save(size);
        return CatalogDtos.SizeDto.builder().id(updated.getId()).name(updated.getName()).sortOrder(updated.getSortOrder()).build();
    }

    @Transactional
    public void deleteSize(Long id) {
        Size size = sizeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.SIZE_NOT_FOUND));
        if (productVariantRepository.existsBySizeId(id)) {
            throw new BusinessException(ErrorCode.SIZE_IN_USE);
        }
        sizeRepository.delete(size);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.OptionSuggestionsDto getOptionSuggestions() {
        List<String> colorNames = colorRepository.findAllByOrderByIdAsc().stream().map(Color::getName).toList();
        List<String> sizeNames = sizeRepository.findAllByOrderBySortOrderAscIdAsc().stream().map(Size::getName).toList();
        Map<String, List<String>> values = new LinkedHashMap<>();
        values.put("Màu sắc", colorNames);
        values.put("Kích thước", sizeNames);
        return CatalogDtos.OptionSuggestionsDto.builder()
                .names(List.of("Màu sắc", "Kích thước"))
                .values(values)
                .build();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> filterPublicProducts(
            String categorySlug,
            String keyword,
            String color,
            String size,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean isNew,
            Boolean isBestSeller,
            Boolean onSale,
            String sort
    ) {
        return filterPublicProducts(
                categorySlug, keyword, color, size, minPrice, maxPrice, isNew, isBestSeller, onSale, null, sort
        );
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> filterPublicProducts(
            String categorySlug,
            String keyword,
            String color,
            String size,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean isNew,
            Boolean isBestSeller,
            Boolean onSale,
            Boolean hotDeals,
            String sort
    ) {
        List<Product> activeProducts = productRepository.findByIsActiveTrueOrderByCreatedAtDesc();
        Set<Long> matchingCategoryIds = resolveCategoryFilterIds(categorySlug);
        boolean filterNuNew = "hang-nu-moi-ve".equalsIgnoreCase(categorySlug);
        boolean filterNamNew = "hang-nam-moi-ve".equalsIgnoreCase(categorySlug);
        boolean filterNuSale = "sale-nu".equalsIgnoreCase(categorySlug);
        boolean filterNamSale = "sale-nam".equalsIgnoreCase(categorySlug);
        boolean filterSaleAll = "sale".equalsIgnoreCase(categorySlug) || "san-pham-giam-gia".equalsIgnoreCase(categorySlug);

        Map<Long, ProductReviewStat> reviewStats = getReviewStatsMap();
        Map<Long, Integer> soldMap = getSoldMap();

        List<CatalogDtos.ProductResponseDto> filtered = activeProducts.stream()
                .filter(p -> {
                    if (filterNuNew) {
                        return p.isNew() && belongsToRootSlug(p.getCategory(), "nu");
                    }
                    if (filterNamNew) {
                        return p.isNew() && belongsToRootSlug(p.getCategory(), "nam");
                    }
                    if (filterNuSale) {
                        return p.getDiscountPercent() > 0 && belongsToRootSlug(p.getCategory(), "nu");
                    }
                    if (filterNamSale) {
                        return p.getDiscountPercent() > 0 && belongsToRootSlug(p.getCategory(), "nam");
                    }
                    if (filterSaleAll) {
                        return p.getDiscountPercent() > 0;
                    }
                    if (!matchingCategoryIds.isEmpty()) {
                        return matchingCategoryIds.contains(p.getCategory().getId());
                    }
                    return categorySlug == null || categorySlug.isBlank() || "all".equalsIgnoreCase(categorySlug);
                })
                .filter(p -> {
                    if (keyword == null || keyword.isBlank()) return true;
                    String normKw = SlugUtils.normalizeSearchText(keyword);
                    String normName = SlugUtils.normalizeSearchText(p.getName());
                    String normCat = p.getCategory() != null ? SlugUtils.normalizeSearchText(p.getCategory().getName()) : "";
                    String normSku = p.getSkuPrefix() != null ? p.getSkuPrefix().toLowerCase(Locale.ROOT) : "";

                    if (normName.contains(normKw) || normCat.contains(normKw) || normSku.contains(normKw)) {
                        return true;
                    }

                    String[] tokens = normKw.split("\\s+");
                    if (tokens.length > 1) {
                        String combined = normName + " " + normCat;
                        for (String token : tokens) {
                            if (!combined.contains(token)) {
                                return false;
                            }
                        }
                        return true;
                    }
                    return false;
                })
                .filter(p -> {
                    if (color == null || color.isBlank()) return true;
                    return p.getProductColors().stream()
                            .filter(ProductColor::isActive)
                            .anyMatch(pc -> pc.getColor().getName().equalsIgnoreCase(color.trim()));
                })
                .filter(p -> {
                    if (size == null || size.isBlank()) return true;
                    return p.getProductColors().stream()
                            .filter(ProductColor::isActive)
                            .flatMap(pc -> pc.getVariants().stream())
                            .anyMatch(v -> v.getSize().getName().equalsIgnoreCase(size.trim()) && v.getStock() > 0);
                })
                .filter(p -> minPrice == null || p.getEffectivePrice().compareTo(minPrice) >= 0)
                .filter(p -> maxPrice == null || p.getEffectivePrice().compareTo(maxPrice) <= 0)
                .filter(p -> isNew == null || p.isNew() == isNew)
                .filter(p -> isBestSeller == null || p.isBestSeller() == isBestSeller)
                .filter(p -> onSale == null || (!onSale || p.getDiscountPercent() > 0))
                .filter(p -> !Boolean.TRUE.equals(hotDeals) || p.isBestSeller() || p.getDiscountPercent() > 0)
                .map(p -> {
                    ProductReviewStat stat = reviewStats.get(p.getId());
                    double rating = stat != null ? stat.avgRating : 5.0;
                    int count = stat != null ? stat.reviewCount : 0;
                    return catalogMapper.toProductDto(p, false, rating, count, soldMap.getOrDefault(p.getId(), 0));
                })
                .collect(Collectors.toCollection(ArrayList::new));

        if ("price_asc".equalsIgnoreCase(sort) || "price-asc".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(CatalogDtos.ProductResponseDto::getEffectivePrice));
        } else if ("price_desc".equalsIgnoreCase(sort) || "price-desc".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(CatalogDtos.ProductResponseDto::getEffectivePrice).reversed());
        } else if ("best_seller".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparingInt(CatalogDtos.ProductResponseDto::getSold).reversed());
        } else if (Boolean.TRUE.equals(hotDeals) && (sort == null || sort.isBlank())) {
            filtered.sort(Comparator
                    .comparing(CatalogDtos.ProductResponseDto::isBestSeller).reversed()
                    .thenComparing(Comparator.comparingInt(CatalogDtos.ProductResponseDto::getDiscountPercent).reversed())
                    .thenComparing(Comparator.comparingInt(CatalogDtos.ProductResponseDto::getSold).reversed()));
        } else if (keyword != null && !keyword.isBlank()) {
            final String normKw = SlugUtils.normalizeSearchText(keyword);
            filtered.sort((a, b) -> {
                String normA = SlugUtils.normalizeSearchText(a.getName());
                String normB = SlugUtils.normalizeSearchText(b.getName());
                boolean aExact = normA.contains(normKw);
                boolean bExact = normB.contains(normKw);
                if (aExact && !bExact) return -1;
                if (!aExact && bExact) return 1;

                boolean aStart = normA.startsWith(normKw);
                boolean bStart = normB.startsWith(normKw);
                if (aStart && !bStart) return -1;
                if (!aStart && bStart) return 1;

                return 0;
            });
        }

        return filtered;
    }

    public static String buildProductSlug(Product p) {
        return CatalogMapper.buildProductSlug(p);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto getProductBySlug(String slug) {
        if (slug == null || slug.isBlank() || slug.trim().matches("^\\d+$")) {
            throw new ResourceNotFoundException(ErrorCode.INVALID_PRODUCT_SLUG);
        }
        String clean = slug.trim().toLowerCase();

        Optional<Product> productOpt = productRepository.findBySlug(clean);

        if (productOpt.isEmpty() && clean.contains("-ms-")) {
            int msIdx = clean.lastIndexOf("-ms-");
            String baseSlug = clean.substring(0, msIdx);
            String skuPart = clean.substring(msIdx + 4);

            productOpt = productRepository.findBySlug(baseSlug);
            if (productOpt.isEmpty() && !skuPart.isBlank()) {
                productOpt = productRepository.findFirstBySkuPrefixIgnoreCase(skuPart);
            }
        }

        if (productOpt.isEmpty()) {
            productOpt = productRepository.findFirstBySkuPrefixIgnoreCase(clean);
        }

        Product product = productOpt.orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        return catalogMapper.toProductDto(product, true);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto getProductById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        return catalogMapper.toProductDto(product, true);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto getProductDetail(String idOrSlug) {
        return getProductBySlug(idOrSlug);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ReviewDto> getProductReviews(Long productId) {
        return reviewService.getProductReviews(productId);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ReviewEligibilityDto getReviewEligibility(Long productId) {
        return reviewService.getReviewEligibility(productId);
    }

    @Transactional
    public CatalogDtos.ReviewDto addProductReview(Long productId, CatalogDtos.CreateReviewRequest request) {
        return reviewService.addProductReview(productId, request);
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.VoucherDto> getActiveVouchers() {
        return voucherQueryService.getActiveVouchers();
    }

    @Transactional(readOnly = true)
    public OrderDtos.ValidateVoucherResponse validateVoucher(OrderDtos.ValidateVoucherRequest request) {
        return voucherQueryService.validateVoucher(request);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> getAllAdminProducts() {
        Map<Long, ProductReviewStat> reviewStats = getReviewStatsMap();
        Map<Long, Integer> soldMap = getSoldMap();
        return productRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(p -> {
                    ProductReviewStat stat = reviewStats.get(p.getId());
                    double rating = stat != null ? stat.avgRating : 5.0;
                    int count = stat != null ? stat.reviewCount : 0;
                    return catalogMapper.toProductDto(p, true, rating, count, soldMap.getOrDefault(p.getId(), 0));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.VariantDto> getAllVariantsForImport() {
        return productVariantRepository.findAll().stream()
                .filter(v -> v.getProductColor() != null && v.getProductColor().isActive())
                .map(v -> {
                    ProductColor pc = v.getProductColor();
                    Product p = pc.getProduct();
                    String img = pc.getImages().isEmpty() ? null : pc.getImages().get(0).getImageUrl();
                    return CatalogDtos.VariantDto.builder()
                            .id(v.getId())
                            .sku(v.getSku())
                            .price(v.getPrice())
                            .costPrice(v.getCostPrice())
                            .stock(v.getStock())
                            .size(CatalogDtos.SizeDto.builder().id(v.getSize().getId()).name(v.getSize().getName()).sortOrder(v.getSize().getSortOrder()).build())
                            .colorName(pc.getColor().getName())
                            .hexCode(pc.getColor().getHexCode())
                            .productId(p.getId())
                            .productName(p.getName())
                            .imageUrl(img)
                            .build();
                })
                .toList();
    }

    @Transactional
    public CatalogDtos.CategoryDto createCategory(CatalogDtos.CategoryUpsertRequest request) {
        String slug = (request.getSlug() == null || request.getSlug().isBlank())
                ? SlugUtils.toSlug(request.getName())
                : SlugUtils.toSlug(request.getSlug());
        if (categoryRepository.existsBySlug(slug)) {
            slug = slug + "-" + (System.currentTimeMillis() % 10000);
        }
        Category parent = request.getParentId() == null ? null :
                categoryRepository.findById(request.getParentId())
                        .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));

        Category category = Category.builder()
                .name(request.getName().trim())
                .slug(slug)
                .description(request.getDescription())
                .parent(parent)
                .isActive(request.getIsActive() == null || request.getIsActive())
                .build();
        Category saved = categoryRepository.save(category);
        return catalogMapper.toCategoryTreeDto(saved);
    }

    @Transactional
    public CatalogDtos.CategoryDto updateCategory(Long id, CatalogDtos.CategoryUpsertRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        category.setName(request.getName().trim());
        if (request.getSlug() != null && !request.getSlug().isBlank()) {
            category.setSlug(SlugUtils.toSlug(request.getSlug()));
        }
        category.setDescription(request.getDescription());
        if (request.getParentId() != null && !request.getParentId().equals(id)) {
            Category parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));
            category.setParent(parent);
        } else if (request.getParentId() == null) {
            category.setParent(null);
        }
        if (request.getIsActive() != null) {
            category.setActive(request.getIsActive());
        }
        return catalogMapper.toCategoryTreeDto(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        if (category.getChildren() != null && !category.getChildren().isEmpty()) {
            throw new BusinessException(ErrorCode.CATEGORY_HAS_CHILDREN);
        }
        if (productRepository.countByCategoryId(id) > 0) {
            throw new BusinessException(ErrorCode.CATEGORY_HAS_PRODUCTS);
        }
        categoryRepository.delete(category);
    }

    private static class PendingInitialStock {
        final ProductVariant variant;
        final int quantity;
        final BigDecimal unitCost;

        PendingInitialStock(ProductVariant variant, int quantity, BigDecimal unitCost) {
            this.variant = variant;
            this.quantity = quantity;
            this.unitCost = unitCost;
        }
    }

    @Transactional
    public CatalogDtos.ProductResponseDto createAdminProduct(CatalogDtos.AdminProductUpsertRequest request) {
        Category category = resolveCategoryByIdOrSlug(request.getCategory());
        String baseSlug = SlugUtils.toSlug(request.getName());
        String slug = productRepository.existsBySlug(baseSlug)
                ? baseSlug + "-" + (System.currentTimeMillis() % 10000)
                : baseSlug;

        boolean active = !"draft".equalsIgnoreCase(request.getStatus());
        BigDecimal resolvedBasePrice = request.getPrice() == null ? BigDecimal.ZERO : request.getPrice();

        if (active) {
            if (resolvedBasePrice.compareTo(new BigDecimal("1000")) < 0) {
                throw new BusinessException(ErrorCode.PRODUCT_PRICE_REQUIRED);
            }
            boolean hasImages = (request.getImages() != null && !request.getImages().isEmpty()) ||
                    (request.getColorImages() != null && request.getColorImages().values().stream().anyMatch(list -> list != null && !list.isEmpty()));
            if (!hasImages) {
                throw new BusinessException(ErrorCode.PRODUCT_IMAGES_REQUIRED);
            }

            boolean hasVariants = (request.getVariants() != null && !request.getVariants().isEmpty());
            if (!hasVariants) {
                throw new BusinessException(ErrorCode.PRODUCT_VARIANTS_REQUIRED);
            }
        }

        int discountPercent = request.getDiscountPercent() == null
                ? 0
                : Math.min(100, Math.max(0, request.getDiscountPercent()));
        String sanitizedPrefix = SlugUtils.toSkuCode(request.getSku());
        if (sanitizedPrefix.isBlank()) {
            sanitizedPrefix = "LX-" + (10000 + (System.currentTimeMillis() % 90000));
        }

        Product product = Product.builder()
                .category(category)
                .name(request.getName().trim())
                .slug(slug)
                .skuPrefix(sanitizedPrefix)
                .brand((request.getBrand() == null || request.getBrand().isBlank()) ? "LUXE" : request.getBrand().trim())
                .basePrice(resolvedBasePrice)
                .discountPercent(discountPercent)
                .description(request.getDescription())
                .material(request.getMaterial())
                .careInstructions(request.getCareInstructions())
                .isNew(request.getIsNew() == null || request.getIsNew())
                .isBestSeller(Boolean.TRUE.equals(request.getIsBestSeller()))
                .isActive(active)
                .build();

        List<PendingInitialStock> initialStocks = populateColorsAndVariants(product, request, resolvedBasePrice);
        if (active) {
            validateActiveColorsHaveImages(product);
        }
        Product saved = productRepository.save(product);
        recordInitialStockImportIfNeeded(saved, initialStocks);
        return catalogMapper.toProductDto(saved, true);
    }

    private void recordInitialStockImportIfNeeded(Product savedProduct, List<PendingInitialStock> initialStocks) {
        if (initialStocks == null || initialStocks.isEmpty()) {
            return;
        }
        List<PendingInitialStock> nonZero = initialStocks.stream()
                .filter(item -> item.quantity > 0)
                .toList();
        if (nonZero.isEmpty()) {
            return;
        }

        String creatorEmail = securityUtils.getCurrentUserOptional()
                .map(User::getEmail)
                .orElse("admin@luxe.vn");
        String importCode = "NK-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
                + "-" + (1000 + (System.currentTimeMillis() % 9000));

        StockImport stockImport = StockImport.builder()
                .importCode(importCode)
                .supplierName("Nhập kho khởi tạo khi thêm sản phẩm")
                .note("Tồn kho đầu kỳ của sản phẩm " + savedProduct.getName() + " (" + savedProduct.getSkuPrefix() + ")")
                .createdByEmail(creatorEmail)
                .build();

        for (PendingInitialStock pending : nonZero) {
            ProductVariant variant = pending.variant;
            variant.importStock(pending.quantity, pending.unitCost);
            productVariantRepository.save(variant);

            BigDecimal subtotal = pending.unitCost.multiply(BigDecimal.valueOf(pending.quantity));
            stockImport.addItem(StockImportItem.builder()
                    .variant(variant)
                    .quantity(pending.quantity)
                    .unitCost(pending.unitCost)
                    .subtotal(subtotal)
                    .build());
        }

        stockImportRepository.save(stockImport);
    }

    @Transactional
    public CatalogDtos.ProductResponseDto updateAdminProduct(Long id, CatalogDtos.AdminProductUpsertRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));

        Category category = resolveCategoryByIdOrSlug(request.getCategory());
        product.setCategory(category);
        product.setName(request.getName().trim());
        if (request.getPrice() != null) {
            product.setBasePrice(request.getPrice());
        }
        if (request.getDiscountPercent() != null) {
            product.setDiscountPercent(Math.min(100, Math.max(0, request.getDiscountPercent())));
        }
        if (request.getDescription() != null) {
            product.setDescription(request.getDescription());
        }
        if (request.getMaterial() != null) {
            product.setMaterial(request.getMaterial());
        }
        if (request.getCareInstructions() != null) {
            product.setCareInstructions(request.getCareInstructions());
        }
        if (request.getBrand() != null && !request.getBrand().isBlank()) {
            product.setBrand(request.getBrand().trim());
        }
        if (request.getSku() != null && !request.getSku().isBlank()) {
            String cleanPrefix = SlugUtils.toSkuCode(request.getSku());
            if (!cleanPrefix.isBlank()) {
                product.setSkuPrefix(cleanPrefix);
            }
        }
        if (request.getIsNew() != null) {
            product.setNew(request.getIsNew());
        }
        if (request.getIsBestSeller() != null) {
            product.setBestSeller(request.getIsBestSeller());
        }
        if (request.getStatus() != null) {
            boolean active = !"draft".equalsIgnoreCase(request.getStatus());
            product.setActive(active);
            if (active) {
                if (product.getBasePrice() == null || product.getBasePrice().compareTo(new BigDecimal("1000")) < 0) {
                    throw new BusinessException(ErrorCode.PRODUCT_PRICE_REQUIRED);
                }
                boolean hasImgs = product.getProductColors().stream().filter(ProductColor::isActive).anyMatch(pc -> !pc.getImages().isEmpty()) ||
                        (request.getImages() != null && !request.getImages().isEmpty()) ||
                        (request.getColorImages() != null && request.getColorImages().values().stream().anyMatch(list -> list != null && !list.isEmpty()));
                if (!hasImgs) {
                    throw new BusinessException(ErrorCode.PRODUCT_IMAGES_REQUIRED);
                }
                boolean hasVars = product.getProductColors().stream()
                        .filter(ProductColor::isActive)
                        .anyMatch(pc -> !pc.getVariants().isEmpty());
                boolean hasIncomingVars = request.getVariants() != null && !request.getVariants().isEmpty();
                if (!hasVars && !hasIncomingVars) {
                    throw new BusinessException(ErrorCode.PRODUCT_VARIANTS_REQUIRED);
                }
            }
        }

        List<PendingInitialStock> newlyAddedInitialStocks = List.of();
        if (request.getVariants() != null && !request.getVariants().isEmpty()) {
            newlyAddedInitialStocks = mergeColorsAndVariantsOnUpdate(product, request);
        } else if (request.getImages() != null && !request.getImages().isEmpty() && !product.getProductColors().isEmpty()) {
            ProductColor firstColor = product.getProductColors().get(0);
            firstColor.getImages().clear();
            int ord = 0;
            for (String img : request.getImages()) {
                if (img != null && !img.isBlank()) {
                    firstColor.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                }
            }
        }

        if (product.isActive()) {
            validateActiveColorsHaveImages(product);
        }

        Product saved = productRepository.save(product);
        recordInitialStockImportIfNeeded(saved, newlyAddedInitialStocks);
        return catalogMapper.toProductDto(saved, true);
    }

    @Transactional
    public void deleteAdminProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        product.setActive(false);
        productRepository.save(product);
    }

    private String extractOptionValue(Map<String, String> opts, String type) {
        if (opts == null || opts.isEmpty()) return null;
        for (Map.Entry<String, String> entry : opts.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            String lowerKey = entry.getKey().trim().toLowerCase(Locale.ROOT);
            if ("color".equals(type)) {
                if (lowerKey.contains("màu") || lowerKey.contains("mau") || lowerKey.contains("color")) {
                    return entry.getValue().trim();
                }
            } else if ("size".equals(type)) {
                if (lowerKey.contains("kích") || lowerKey.contains("kich") || lowerKey.contains("size") || lowerKey.contains("cỡ")) {
                    return entry.getValue().trim();
                }
            }
        }
        return null;
    }

    private List<String> findColorImagesCaseInsensitive(Map<String, List<String>> colorImages, String colorName) {
        if (colorImages == null || colorName == null) return null;
        List<String> exact = colorImages.get(colorName);
        if (exact != null && !exact.isEmpty()) return exact;
        for (Map.Entry<String, List<String>> entry : colorImages.entrySet()) {
            if (entry.getKey() != null && entry.getKey().trim().equalsIgnoreCase(colorName.trim())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean containsColorKeyCaseInsensitive(Map<String, List<String>> colorImages, String colorName) {
        if (colorImages == null || colorName == null) return false;
        for (String key : colorImages.keySet()) {
            if (key != null && key.trim().equalsIgnoreCase(colorName.trim())) {
                return true;
            }
        }
        return false;
    }

    private void validateActiveColorsHaveImages(Product product) {
        boolean hasColorWithoutImages = product.getProductColors().stream()
                .filter(ProductColor::isActive)
                .anyMatch(pc -> pc.getImages() == null || pc.getImages().isEmpty());
        if (hasColorWithoutImages) {
            throw new BusinessException(ErrorCode.PRODUCT_COLOR_IMAGES_REQUIRED);
        }
    }

    private List<PendingInitialStock> populateColorsAndVariants(
            Product product,
            CatalogDtos.AdminProductUpsertRequest request,
            BigDecimal resolvedBasePrice
    ) {
        List<PendingInitialStock> pendingInitialStocks = new ArrayList<>();
        Set<String> batchSkus = new HashSet<>();
        List<String> fallbackImages = (request.getImages() == null || request.getImages().isEmpty())
                ? List.of()
                : request.getImages();
        boolean usesColorGalleries = request.getColorImages() != null && !request.getColorImages().isEmpty();

        if (request.getVariants() == null || request.getVariants().isEmpty()) {
            Color defaultColor = getOrCreateColor("Mặc định");
            Size defaultSize = getOrCreateSize("Freesize");
            ProductColor pc = ProductColor.builder().color(defaultColor).isActive(false).build();
            int order = 0;
            for (String img : fallbackImages) {
                if (img != null && !img.isBlank()) {
                    pc.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(order++).build());
                }
            }
            String sku = ensureUniqueSku(product.getSkuPrefix() + "-DRAFT", batchSkus);
            BigDecimal defaultCost = resolvedBasePrice.multiply(new BigDecimal("0.55")).setScale(0, RoundingMode.HALF_UP);
            ProductVariant draftVariant = ProductVariant.builder()
                    .size(defaultSize)
                    .sku(sku)
                    .price(resolvedBasePrice)
                    .costPrice(defaultCost)
                    .stock(0)
                    .build();
            pc.addVariant(draftVariant);
            product.addProductColor(pc);
            int reqStock = request.getStock() == null ? 0 : Math.max(0, request.getStock());
            if (reqStock > 0) {
                pendingInitialStocks.add(new PendingInitialStock(draftVariant, reqStock, defaultCost));
            }
            return pendingInitialStocks;
        }

        Map<String, ProductColor> colorGroupMap = new LinkedHashMap<>();
        int index = 1;
        for (CatalogDtos.AdminVariantPayloadDto vReq : request.getVariants()) {
            Map<String, String> opts = vReq.getOptions() == null ? Map.of() : vReq.getOptions();
            String extractedColor = extractOptionValue(opts, "color");
            String colorName = (extractedColor != null && !extractedColor.isBlank()) ? extractedColor : "Mặc định";
            String extractedSize = extractOptionValue(opts, "size");
            String sizeName = (extractedSize != null && !extractedSize.isBlank()) ? extractedSize : "Freesize";

            ProductColor pc = colorGroupMap.computeIfAbsent(colorName, cn -> {
                Color color = getOrCreateColor(cn);
                ProductColor created = ProductColor.builder().color(color).isActive(true).build();
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), cn);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    int ord = 0;
                    for (String img : specificImgs) {
                        if (img != null && !img.isBlank()) {
                            created.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                        }
                    }
                } else if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                    created.addImage(ProductImage.builder().imageUrl(vReq.getImage().trim()).displayOrder(0).build());
                } else if (!usesColorGalleries) {
                    int ord = 0;
                    for (String img : fallbackImages) {
                        if (img != null && !img.isBlank()) {
                            created.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                        }
                    }
                }
                product.addProductColor(created);
                return created;
            });

            if (vReq.getImage() != null && !vReq.getImage().isBlank()
                    && pc.getImages().stream().noneMatch(i -> i.getImageUrl().equals(vReq.getImage().trim()))) {
                pc.addImage(ProductImage.builder()
                        .imageUrl(vReq.getImage().trim())
                        .displayOrder(pc.getImages().size())
                        .build());
            }

            Size size = getOrCreateSize(sizeName);
            String cleanedReqSku = SlugUtils.toSkuCode(vReq.getSku());
            String fallbackSku = SlugUtils.toSkuCode(product.getSkuPrefix() + "-" + colorName + "-" + size.getName());
            String candidateSku = cleanedReqSku.isBlank()
                    ? (fallbackSku.isBlank() ? product.getSkuPrefix() + "-" + index : fallbackSku)
                    : cleanedReqSku;
            index++;

            BigDecimal variantPrice = (vReq.getPrice() == null || vReq.getPrice().compareTo(BigDecimal.ZERO) <= 0)
                    ? resolvedBasePrice
                    : vReq.getPrice();
            BigDecimal variantCost = vReq.getCostPrice() == null
                    ? variantPrice.multiply(new BigDecimal("0.55")).setScale(0, RoundingMode.HALF_UP)
                    : vReq.getCostPrice();

            ProductVariant variant = ProductVariant.builder()
                    .size(size)
                    .sku(ensureUniqueSku(candidateSku, batchSkus))
                    .price(variantPrice)
                    .costPrice(variantCost)
                    .stock(0)
                    .build();
            pc.addVariant(variant);

            int initialQty = Math.max(0, vReq.getStock());
            if (initialQty > 0) {
                pendingInitialStocks.add(new PendingInitialStock(variant, initialQty, variantCost));
            }
        }
        return pendingInitialStocks;
    }

    private List<PendingInitialStock> mergeColorsAndVariantsOnUpdate(
            Product product,
            CatalogDtos.AdminProductUpsertRequest request
    ) {
        List<PendingInitialStock> newlyAddedStocks = new ArrayList<>();
        Set<String> batchSkus = new HashSet<>();
        BigDecimal effectiveBasePrice = request.getPrice() != null ? request.getPrice() : product.getBasePrice();
        List<String> fallbackImages = (request.getImages() == null || request.getImages().isEmpty())
                ? List.of()
                : request.getImages();
        boolean usesColorGalleries = request.getColorImages() != null && !request.getColorImages().isEmpty();

        Map<String, ProductColor> existingColorsByLowerName = new LinkedHashMap<>();
        for (ProductColor pc : product.getProductColors()) {
            existingColorsByLowerName.put(pc.getColor().getName().toLowerCase(Locale.ROOT), pc);
        }

        Set<String> activeColorKeysInRequest = new LinkedHashSet<>();
        Map<String, Set<Long>> keptVariantIdsByColor = new LinkedHashMap<>();
        Set<String> updatedColorImages = new LinkedHashSet<>();
        int index = 1;

        for (CatalogDtos.AdminVariantPayloadDto vReq : request.getVariants()) {
            Map<String, String> opts = vReq.getOptions() == null ? Map.of() : vReq.getOptions();
            String extractedColor = extractOptionValue(opts, "color");
            String colorName = ((extractedColor != null && !extractedColor.isBlank()) ? extractedColor : "Mặc định").trim();
            String extractedSize = extractOptionValue(opts, "size");
            String sizeName = ((extractedSize != null && !extractedSize.isBlank()) ? extractedSize : "Freesize").trim();
            String colorKey = colorName.toLowerCase(Locale.ROOT);
            activeColorKeysInRequest.add(colorKey);
            Set<Long> keptIds = keptVariantIdsByColor.computeIfAbsent(colorKey, k -> new HashSet<>());

            ProductColor pc = existingColorsByLowerName.get(colorKey);
            if (pc == null) {
                Color color = getOrCreateColor(colorName);
                pc = ProductColor.builder().color(color).isActive(true).build();
                int ord = 0;
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    for (String img : specificImgs) {
                        if (img != null && !img.isBlank()) {
                            pc.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                        }
                    }
                } else if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                    pc.addImage(ProductImage.builder().imageUrl(vReq.getImage().trim()).displayOrder(ord++).build());
                } else if (!usesColorGalleries) {
                    for (String img : fallbackImages) {
                        if (img != null && !img.isBlank()) {
                            pc.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                        }
                    }
                }
                product.addProductColor(pc);
                existingColorsByLowerName.put(colorKey, pc);
                updatedColorImages.add(colorKey);
            } else if (!updatedColorImages.contains(colorKey)) {
                updatedColorImages.add(colorKey);
                pc.setActive(true);
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    pc.getImages().clear();
                    int ord = 0;
                    for (String img : specificImgs) {
                        if (img != null && !img.isBlank()) {
                            pc.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                        }
                    }
                } else if (usesColorGalleries && containsColorKeyCaseInsensitive(request.getColorImages(), colorName)) {
                    pc.getImages().clear();
                } else if (!usesColorGalleries && pc.getImages().isEmpty() && !fallbackImages.isEmpty()) {
                    int ord = 0;
                    for (String img : fallbackImages) {
                        if (img != null && !img.isBlank()) {
                            pc.addImage(ProductImage.builder().imageUrl(img.trim()).displayOrder(ord++).build());
                        }
                    }
                }
            }

            if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                String trimmedImg = vReq.getImage().trim();
                if (pc.getImages().stream().noneMatch(i -> i.getImageUrl().equals(trimmedImg))) {
                    pc.addImage(ProductImage.builder()
                            .imageUrl(trimmedImg)
                            .displayOrder(pc.getImages().size())
                            .build());
                }
            }

            Size size = getOrCreateSize(sizeName);
            String cleanedReqSku = SlugUtils.toSkuCode(vReq.getSku());
            String fallbackSku = SlugUtils.toSkuCode(product.getSkuPrefix() + "-" + colorName + "-" + size.getName());
            String candidateSku = cleanedReqSku.isBlank()
                    ? (fallbackSku.isBlank() ? product.getSkuPrefix() + "-" + index : fallbackSku)
                    : cleanedReqSku;
            index++;

            ProductVariant matchedVariant = null;
            if (vReq.getId() != null) {
                for (ProductVariant ev : pc.getVariants()) {
                    if (vReq.getId().equals(ev.getId())) {
                        matchedVariant = ev;
                        break;
                    }
                }
            }
            if (matchedVariant == null) {
                for (ProductVariant ev : pc.getVariants()) {
                    if (ev.getSize().getName().equalsIgnoreCase(size.getName())) {
                        matchedVariant = ev;
                        break;
                    }
                }
            }

            BigDecimal variantPrice = (vReq.getPrice() == null || vReq.getPrice().compareTo(BigDecimal.ZERO) <= 0)
                    ? effectiveBasePrice
                    : vReq.getPrice();

            if (matchedVariant != null) {
                if (matchedVariant.getId() != null) {
                    keptIds.add(matchedVariant.getId());
                }
                matchedVariant.setSize(size);
                if (!matchedVariant.getSku().equalsIgnoreCase(candidateSku)) {
                    matchedVariant.setSku(ensureUniqueSku(candidateSku, batchSkus));
                } else {
                    batchSkus.add(matchedVariant.getSku().toUpperCase(Locale.ROOT));
                }
                matchedVariant.setPrice(variantPrice);
                if (vReq.getCostPrice() != null) {
                    matchedVariant.updateCostPrice(vReq.getCostPrice());
                } else if (matchedVariant.getCostPrice() == null) {
                    matchedVariant.updateCostPrice(variantPrice.multiply(new BigDecimal("0.55")).setScale(0, RoundingMode.HALF_UP));
                }
            } else {
                BigDecimal variantCost = vReq.getCostPrice() == null
                        ? variantPrice.multiply(new BigDecimal("0.55")).setScale(0, RoundingMode.HALF_UP)
                        : vReq.getCostPrice();
                ProductVariant createdVariant = ProductVariant.builder()
                        .size(size)
                        .sku(ensureUniqueSku(candidateSku, batchSkus))
                        .price(variantPrice)
                        .costPrice(variantCost)
                        .stock(0)
                        .build();
                pc.addVariant(createdVariant);
                int initialQty = Math.max(0, vReq.getStock());
                if (initialQty > 0) {
                    newlyAddedStocks.add(new PendingInitialStock(createdVariant, initialQty, variantCost));
                }
            }
        }

        // Clean up or deactivate colors and variants removed by the admin during edit
        Iterator<ProductColor> colorIter = product.getProductColors().iterator();
        while (colorIter.hasNext()) {
            ProductColor pc = colorIter.next();
            String colorKey = pc.getColor().getName().toLowerCase(Locale.ROOT);

            if (!activeColorKeysInRequest.contains(colorKey)) {
                boolean hasHistory = pc.getVariants().stream()
                        .anyMatch(v -> v.getId() != null && isVariantReferencedInHistory(v.getId()));
                if (!hasHistory) {
                    for (ProductVariant v : pc.getVariants()) {
                        if (v.getId() != null) {
                            cartItemRepository.deleteByVariantId(v.getId());
                        }
                    }
                    colorIter.remove();
                } else {
                    pc.setActive(false);
                    for (ProductVariant v : pc.getVariants()) {
                        v.clearStockForDiscontinuedVariant();
                    }
                }
            } else {
                Set<Long> keptIds = keptVariantIdsByColor.getOrDefault(colorKey, Set.of());
                Iterator<ProductVariant> varIter = pc.getVariants().iterator();
                while (varIter.hasNext()) {
                    ProductVariant ev = varIter.next();
                    if (ev.getId() != null && !keptIds.contains(ev.getId())) {
                        if (!isVariantReferencedInHistory(ev.getId())) {
                            cartItemRepository.deleteByVariantId(ev.getId());
                            varIter.remove();
                        } else {
                            ev.clearStockForDiscontinuedVariant();
                        }
                    }
                }
            }
        }

        return newlyAddedStocks;
    }

    private boolean isVariantReferencedInHistory(Long variantId) {
        return orderItemRepository.existsByVariantId(variantId)
                || stockImportItemRepository.existsByVariantId(variantId);
    }

    private String ensureUniqueSku(String candidate, Set<String> batchSkus) {
        String clean = SlugUtils.toSkuCode(candidate);
        if (clean.isBlank()) {
            clean = "LX-" + (10000 + (System.currentTimeMillis() % 90000));
        }
        if (clean.length() > 35) {
            clean = clean.substring(0, 35).replaceAll("-+$", "");
        }
        String upper = clean.toUpperCase(Locale.ROOT);
        if (!batchSkus.contains(upper) && !productVariantRepository.existsBySkuIgnoreCase(clean)) {
            batchSkus.add(upper);
            return clean;
        }
        int suffix = 2;
        while (true) {
            String next = clean + "-" + suffix;
            String nextUpper = next.toUpperCase(Locale.ROOT);
            if (!batchSkus.contains(nextUpper) && !productVariantRepository.existsBySkuIgnoreCase(next)) {
                batchSkus.add(nextUpper);
                return next;
            }
            suffix++;
        }
    }

    private Color getOrCreateColor(String name) {
        String trimmed = (name == null || name.isBlank()) ? "Đen" : name.trim();
        return colorRepository.findByNameIgnoreCase(trimmed)
                .map(existing -> {
                    String betterHex = colorHexResolver.resolveColorHex(trimmed);
                    if (!betterHex.equalsIgnoreCase(existing.getHexCode())) {
                        existing.setHexCode(betterHex);
                        return colorRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> colorRepository.save(Color.builder()
                        .name(trimmed)
                        .hexCode(colorHexResolver.resolveColorHex(trimmed))
                        .build()));
    }

    private Size getOrCreateSize(String name) {
        String trimmed = (name == null || name.isBlank()) ? "M" : name.trim().toUpperCase(Locale.ROOT);
        return sizeRepository.findByNameIgnoreCase(trimmed)
                .orElseGet(() -> {
                    int order = switch (trimmed) {
                        case "XS" -> 1;
                        case "S" -> 2;
                        case "M" -> 3;
                        case "L" -> 4;
                        case "XL" -> 5;
                        case "XXL" -> 6;
                        default -> 10;
                    };
                    return sizeRepository.save(Size.builder().name(trimmed).sortOrder(order).build());
                });
    }

    private Category resolveCategoryByIdOrSlug(String idOrSlug) {
        if (idOrSlug == null || idOrSlug.isBlank()) {
            return categoryRepository.findAllByOrderByIdAsc().stream().findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        }
        try {
            Long id = Long.parseLong(idOrSlug.trim());
            return categoryRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        } catch (NumberFormatException ignored) {
            return categoryRepository.findBySlug(idOrSlug.trim())
                    .orElseGet(() -> categoryRepository.findAllByOrderByIdAsc().stream()
                            .filter(c -> c.getName().equalsIgnoreCase(idOrSlug.trim()))
                            .findFirst()
                            .orElseGet(() -> categoryRepository.findAllByOrderByIdAsc().stream().findFirst()
                                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND))));
        }
    }

    private Set<Long> resolveCategoryFilterIds(String slug) {
        if (slug == null || slug.isBlank()) {
            return Set.of();
        }
        return categoryRepository.findBySlug(slug.trim())
                .map(cat -> {
                    Set<Long> ids = new LinkedHashSet<>();
                    collectCategoryTreeIds(cat, ids);
                    return ids;
                })
                .orElse(Set.of());
    }

    private void collectCategoryTreeIds(Category cat, Set<Long> ids) {
        ids.add(cat.getId());
        for (Category child : cat.getChildren()) {
            collectCategoryTreeIds(child, ids);
        }
    }

    private boolean belongsToRootSlug(Category cat, String rootSlug) {
        Category curr = cat;
        while (curr != null) {
            if (rootSlug.equalsIgnoreCase(curr.getSlug())) {
                return true;
            }
            curr = curr.getParent();
        }
        return false;
    }

    private static class ProductReviewStat {
        final double avgRating;
        final int reviewCount;

        ProductReviewStat(double avgRating, int reviewCount) {
            this.avgRating = avgRating;
            this.reviewCount = reviewCount;
        }
    }

    private Map<Long, ProductReviewStat> getReviewStatsMap() {
        return reviewRepository.findReviewStatsGrouped().stream()
                .filter(row -> row != null && row.length >= 3 && row[0] != null)
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> {
                            int count = row[1] != null ? ((Number) row[1]).intValue() : 0;
                            double avg = row[2] != null ? Math.round(((Number) row[2]).doubleValue() * 10.0) / 10.0 : 5.0;
                            return new ProductReviewStat(avg, count);
                        },
                        (existing, replacement) -> existing
                ));
    }

    private Map<Long, Integer> getSoldMap() {
        return orderItemRepository.findTotalSoldByProductGrouped(OrderStatus.CANCELLED).stream()
                .filter(row -> row != null && row.length >= 2 && row[0] != null && row[1] != null)
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> ((Number) row[1]).intValue(),
                        (existing, replacement) -> existing
                ));
    }

    public CatalogDtos.ProductResponseDto toProductDto(Product p, boolean includeAdminPayload) {
        return catalogMapper.toProductDto(p, includeAdminPayload);
    }

    public CatalogDtos.ProductResponseDto toProductDto(Product p, boolean includeAdminPayload, double avgRating, int reviewCount, int soldCount) {
        return catalogMapper.toProductDto(p, includeAdminPayload, avgRating, reviewCount, soldCount);
    }

    public CatalogDtos.ReviewDto toReviewDto(Review r) {
        return catalogMapper.toReviewDto(r);
    }

    public static OrderDtos.VoucherDto toVoucherDto(Voucher v) {
        return CatalogMapper.toVoucherDto(v);
    }
}
