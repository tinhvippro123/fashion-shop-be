package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Color;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductImage;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.Size;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.domain.entity.StockImportItem;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.CartItemRepository;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.ReviewRepository;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single Responsibility Service:
 * Handles Admin Product CRUD, color/variant synchronization, and initial stock-import recording.
 */
@Service
@RequiredArgsConstructor
public class AdminProductService {

    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ReviewRepository reviewRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockImportRepository stockImportRepository;
    private final StockImportItemRepository stockImportItemRepository;
    private final CartItemRepository cartItemRepository;
    private final CategoryService categoryService;
    private final AttributeService attributeService;
    private final CatalogMapper catalogMapper;
    private final SecurityUtils securityUtils;

    private record PendingInitialStock(ProductVariant variant, int quantity, BigDecimal unitCost) {
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> getAllAdminProducts() {
        Map<Long, double[]> reviewStats = loadReviewStats();
        Map<Long, Integer> soldMap = loadSoldMap();
        return productRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(p -> {
                    double[] stat = reviewStats.get(p.getId());
                    double rating = stat != null ? stat[0] : 5.0;
                    int count = stat != null ? (int) stat[1] : 0;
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
    public CatalogDtos.ProductResponseDto createAdminProduct(CatalogDtos.AdminProductUpsertRequest request) {
        Category category = categoryService.resolveCategoryByIdOrSlug(request.getCategory());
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

    @Transactional
    public CatalogDtos.ProductResponseDto updateAdminProduct(Long id, CatalogDtos.AdminProductUpsertRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));

        Category category = categoryService.resolveCategoryByIdOrSlug(request.getCategory());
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
            firstColor.replaceImages(request.getImages());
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

    private void recordInitialStockImportIfNeeded(Product savedProduct, List<PendingInitialStock> initialStocks) {
        if (initialStocks == null || initialStocks.isEmpty()) {
            return;
        }
        List<PendingInitialStock> nonZero = initialStocks.stream()
                .filter(item -> item.quantity() > 0)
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
            ProductVariant variant = pending.variant();
            variant.importStock(pending.quantity(), pending.unitCost());
            productVariantRepository.save(variant);

            BigDecimal subtotal = pending.unitCost().multiply(BigDecimal.valueOf(pending.quantity()));
            stockImport.addItem(StockImportItem.builder()
                    .variant(variant)
                    .quantity(pending.quantity())
                    .unitCost(pending.unitCost())
                    .subtotal(subtotal)
                    .build());
        }

        stockImportRepository.save(stockImport);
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
            Color defaultColor = attributeService.getOrCreateColor("Mặc định");
            Size defaultSize = attributeService.getOrCreateSize("Freesize");
            ProductColor pc = ProductColor.builder().color(defaultColor).isActive(false).build();
            pc.replaceImages(fallbackImages);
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
                Color color = attributeService.getOrCreateColor(cn);
                ProductColor created = ProductColor.builder().color(color).isActive(true).build();
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), cn);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    created.replaceImages(specificImgs);
                } else if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                    created.addImage(ProductImage.builder().imageUrl(vReq.getImage().trim()).displayOrder(0).build());
                } else if (!usesColorGalleries) {
                    created.replaceImages(fallbackImages);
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

            Size size = attributeService.getOrCreateSize(sizeName);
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
                Color color = attributeService.getOrCreateColor(colorName);
                pc = ProductColor.builder().color(color).isActive(true).build();
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    pc.replaceImages(specificImgs);
                } else if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                    pc.addImage(ProductImage.builder().imageUrl(vReq.getImage().trim()).displayOrder(0).build());
                } else if (!usesColorGalleries) {
                    pc.replaceImages(fallbackImages);
                }
                product.addProductColor(pc);
                existingColorsByLowerName.put(colorKey, pc);
                updatedColorImages.add(colorKey);
            } else if (!updatedColorImages.contains(colorKey)) {
                updatedColorImages.add(colorKey);
                pc.setActive(true);
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    pc.replaceImages(specificImgs);
                } else if (usesColorGalleries && containsColorKeyCaseInsensitive(request.getColorImages(), colorName)) {
                    pc.clearImages();
                } else if (!usesColorGalleries && pc.getImages().isEmpty() && !fallbackImages.isEmpty()) {
                    pc.replaceImages(fallbackImages);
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

            Size size = attributeService.getOrCreateSize(sizeName);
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

        // Clean up or deactivate colors and variants via encapsulated domain methods (no raw iterator mutation)
        for (ProductColor pc : new ArrayList<>(product.getProductColors())) {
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
                    product.removeProductColor(pc);
                } else {
                    pc.setActive(false);
                    for (ProductVariant v : pc.getVariants()) {
                        v.clearStockForDiscontinuedVariant();
                    }
                }
            } else {
                Set<Long> keptIds = keptVariantIdsByColor.getOrDefault(colorKey, Set.of());
                for (ProductVariant ev : new ArrayList<>(pc.getVariants())) {
                    if (ev.getId() != null && !keptIds.contains(ev.getId())) {
                        if (!isVariantReferencedInHistory(ev.getId())) {
                            cartItemRepository.deleteByVariantId(ev.getId());
                            pc.removeVariant(ev);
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

    Map<Long, double[]> loadReviewStats() {
        return reviewRepository.findReviewStatsGrouped().stream()
                .filter(row -> row != null && row.length >= 3 && row[0] != null)
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> {
                            int count = row[1] != null ? ((Number) row[1]).intValue() : 0;
                            double avg = row[2] != null ? Math.round(((Number) row[2]).doubleValue() * 10.0) / 10.0 : 5.0;
                            return new double[]{avg, count};
                        },
                        (existing, replacement) -> existing
                ));
    }

    Map<Long, Integer> loadSoldMap() {
        return orderItemRepository.findTotalSoldByProductGrouped(OrderStatus.CANCELLED).stream()
                .filter(row -> row != null && row.length >= 2 && row[0] != null && row[1] != null)
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> ((Number) row[1]).intValue(),
                        (existing, replacement) -> existing
                ));
    }
}
