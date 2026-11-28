package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Storefront Catalog Query & Facade Service:
 * Focuses on public product search/filtering while delegating Category, Attribute, Admin Product,
 * Review, and Voucher responsibilities to dedicated Single-Responsibility services.
 */
@Service
@RequiredArgsConstructor
public class CatalogService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final AttributeService attributeService;
    private final AdminProductService adminProductService;
    private final CatalogMapper catalogMapper;
    private final ReviewService reviewService;
    private final VoucherQueryService voucherQueryService;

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
        Set<Long> matchingCategoryIds = categoryService.resolveCategoryFilterIds(categorySlug);
        boolean filterNuNew = "hang-nu-moi-ve".equalsIgnoreCase(categorySlug);
        boolean filterNamNew = "hang-nam-moi-ve".equalsIgnoreCase(categorySlug);
        boolean filterNuSale = "sale-nu".equalsIgnoreCase(categorySlug);
        boolean filterNamSale = "sale-nam".equalsIgnoreCase(categorySlug);
        boolean filterSaleAll = "sale".equalsIgnoreCase(categorySlug) || "san-pham-giam-gia".equalsIgnoreCase(categorySlug);

        Map<Long, double[]> reviewStats = adminProductService.loadReviewStats();
        Map<Long, Integer> soldMap = adminProductService.loadSoldMap();

        List<CatalogDtos.ProductResponseDto> filtered = activeProducts.stream()
                .filter(p -> {
                    if (filterNuNew) {
                        return p.isNew() && p.getCategory() != null && p.getCategory().belongsToRoot("nu");
                    }
                    if (filterNamNew) {
                        return p.isNew() && p.getCategory() != null && p.getCategory().belongsToRoot("nam");
                    }
                    if (filterNuSale) {
                        return p.getDiscountPercent() > 0 && p.getCategory() != null && p.getCategory().belongsToRoot("nu");
                    }
                    if (filterNamSale) {
                        return p.getDiscountPercent() > 0 && p.getCategory() != null && p.getCategory().belongsToRoot("nam");
                    }
                    if (filterSaleAll) {
                        return p.getDiscountPercent() > 0;
                    }
                    if (!matchingCategoryIds.isEmpty()) {
                        return p.getCategory() != null && matchingCategoryIds.contains(p.getCategory().getId());
                    }
                    return categorySlug == null || categorySlug.isBlank() || "all".equalsIgnoreCase(categorySlug);
                })
                .filter(p -> matchesKeyword(p, keyword))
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
                    double[] stat = reviewStats.get(p.getId());
                    double rating = stat != null ? stat[0] : 5.0;
                    int count = stat != null ? (int) stat[1] : 0;
                    return catalogMapper.toProductDto(p, false, rating, count, soldMap.getOrDefault(p.getId(), 0));
                })
                .collect(Collectors.toCollection(ArrayList::new));

        sortProducts(filtered, sort, hotDeals, keyword);
        return filtered;
    }

    private boolean matchesKeyword(Product p, String keyword) {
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
    }

    private void sortProducts(List<CatalogDtos.ProductResponseDto> filtered, String sort, Boolean hotDeals, String keyword) {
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
        return adminProductService.mapSingleProductWithStats(product, true);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto getProductById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        return adminProductService.mapSingleProductWithStats(product, true);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto getProductDetail(String idOrSlug) {
        return getProductBySlug(idOrSlug);
    }

    // --- Delegated Category operations ---

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getCategoryTree() {
        return categoryService.getCategoryTree();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getAllCategoriesFlat() {
        return categoryService.getAllCategoriesFlat();
    }

    @Transactional
    public CatalogDtos.CategoryDto createCategory(CatalogDtos.CategoryUpsertRequest request) {
        return categoryService.createCategory(request);
    }

    @Transactional
    public CatalogDtos.CategoryDto updateCategory(Long id, CatalogDtos.CategoryUpsertRequest request) {
        return categoryService.updateCategory(id, request);
    }

    @Transactional
    public void deleteCategory(Long id) {
        categoryService.deleteCategory(id);
    }

    // --- Delegated Attribute operations ---

    @Transactional(readOnly = true)
    public List<CatalogDtos.ColorDto> getAllColors() {
        return attributeService.getAllColors();
    }

    @Transactional
    public CatalogDtos.ColorDto createColor(CatalogDtos.ColorDto dto) {
        return attributeService.createColor(dto);
    }

    @Transactional
    public CatalogDtos.ColorDto updateColor(Long id, CatalogDtos.ColorDto dto) {
        return attributeService.updateColor(id, dto);
    }

    @Transactional
    public void deleteColor(Long id) {
        attributeService.deleteColor(id);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.SizeDto> getAllSizes() {
        return attributeService.getAllSizes();
    }

    @Transactional
    public CatalogDtos.SizeDto createSize(CatalogDtos.SizeDto dto) {
        return attributeService.createSize(dto);
    }

    @Transactional
    public CatalogDtos.SizeDto updateSize(Long id, CatalogDtos.SizeDto dto) {
        return attributeService.updateSize(id, dto);
    }

    @Transactional
    public void deleteSize(Long id) {
        attributeService.deleteSize(id);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.OptionSuggestionsDto getOptionSuggestions() {
        return attributeService.getOptionSuggestions();
    }

    // --- Delegated Admin Product operations ---

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> getAllAdminProducts() {
        return adminProductService.getAllAdminProducts();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.VariantDto> getAllVariantsForImport() {
        return adminProductService.getAllVariantsForImport();
    }

    @Transactional
    public CatalogDtos.ProductResponseDto createAdminProduct(CatalogDtos.AdminProductUpsertRequest request) {
        return adminProductService.createAdminProduct(request);
    }

    @Transactional
    public CatalogDtos.ProductResponseDto updateAdminProduct(Long id, CatalogDtos.AdminProductUpsertRequest request) {
        return adminProductService.updateAdminProduct(id, request);
    }

    @Transactional
    public void deleteAdminProduct(Long id) {
        adminProductService.deleteAdminProduct(id);
    }

    // --- Delegated Review, Voucher & Mapper operations ---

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

    public CatalogDtos.ProductResponseDto toProductDto(Product p, boolean includeAdminPayload) {
        return adminProductService.mapSingleProductWithStats(p, includeAdminPayload);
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
