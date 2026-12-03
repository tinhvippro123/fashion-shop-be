package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Color;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.Size;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.domain.entity.StockImportItem;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.event.ProductVariantRemovedEvent;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.mapper.CatalogMapper;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.StockImportItemRepository;
import com.fashionshop.be.repository.StockImportRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Single Responsibility Service:
 * Handles Admin Product CRUD, color/variant synchronization, and initial stock-import recording.
 */
@Service
@RequiredArgsConstructor
public class AdminProductService {

    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockImportRepository stockImportRepository;
    private final StockImportItemRepository stockImportItemRepository;
    private final CategoryService categoryService;
    private final AttributeService attributeService;
    private final ProductStatsService productStatsService;
    private final CatalogMapper catalogMapper;
    private final SecurityUtils securityUtils;
    private final ApplicationEventPublisher eventPublisher;

    private record PendingInitialStock(ProductVariant variant, int quantity, BigDecimal unitCost) {
    }

    private record PreparedVariantInput(
            CatalogDtos.AdminVariantPayloadDto payload,
            String colorName,
            String colorKey,
            String sizeUpper,
            String normalizedCandidateSku
    ) {
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> getAllAdminProducts() {
        Map<Long, double[]> reviewStats = productStatsService.loadReviewStats();
        Map<Long, Integer> soldMap = productStatsService.loadSoldMap();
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
    public CatalogDtos.ProductResponseDto getProductById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        return productStatsService.mapSingleProductWithStats(product, true);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.VariantDto> getAllVariantsForImport() {
        return productVariantRepository.findAllWithDetails().stream()
                .filter(v -> v.getProductColor() != null && v.getProductColor().isActive())
                .map(v -> catalogMapper.toVariantDto(v, true))
                .toList();
    }

    @Transactional
    public CatalogDtos.ProductResponseDto createAdminProduct(CatalogDtos.AdminProductUpsertRequest request) {
        Category category = categoryService.resolveCategoryByIdOrSlug(request.getCategory());
        String baseSlug = SlugUtils.toSlug(request.getName());
        if (baseSlug.length() > 84) {
            baseSlug = baseSlug.substring(0, 84).replaceAll("-+$", "");
        }
        String slug = productRepository.existsBySlug(baseSlug)
                ? baseSlug + "-" + (System.currentTimeMillis() % 10000)
                : baseSlug;

        boolean active = !"draft".equalsIgnoreCase(request.getStatus());
        BigDecimal resolvedBasePrice = request.getPrice() == null ? BigDecimal.ZERO : request.getPrice();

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
        product.validateReadyForSale();
        Product saved = productRepository.save(product);
        recordInitialStockImportIfNeeded(saved, initialStocks);
        return mapSingleProductWithStats(saved, true);
    }

    @Transactional
    public CatalogDtos.ProductResponseDto updateAdminProduct(Long id, CatalogDtos.AdminProductUpsertRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));

        Category category = categoryService.resolveCategoryByIdOrSlug(request.getCategory());
        String cleanPrefix = (request.getSku() != null && !request.getSku().isBlank())
                ? SlugUtils.toSkuCode(request.getSku())
                : null;
        product.updateCatalogDetails(
                category,
                request.getName(),
                request.getBrand(),
                cleanPrefix,
                request.getDescription(),
                request.getMaterial(),
                request.getCareInstructions(),
                request.getIsNew(),
                request.getIsBestSeller()
        );
        if (request.getPrice() != null) {
            product.updateBasePrice(request.getPrice());
        }
        if (request.getDiscountPercent() != null) {
            product.updateDiscountPercent(Math.min(100, Math.max(0, request.getDiscountPercent())));
        }
        if (request.getStatus() != null) {
            product.changePublishState(!"draft".equalsIgnoreCase(request.getStatus()));
        }

        List<PendingInitialStock> newlyAddedInitialStocks = List.of();
        if (request.getVariants() != null && !request.getVariants().isEmpty()) {
            newlyAddedInitialStocks = mergeColorsAndVariantsOnUpdate(product, request);
        } else if (request.getImages() != null && !request.getImages().isEmpty() && !product.getProductColors().isEmpty()) {
            ProductColor firstColor = product.getProductColors().get(0);
            firstColor.replaceImages(request.getImages());
        }

        product.validateReadyForSale();

        Product saved = productRepository.save(product);
        recordInitialStockImportIfNeeded(saved, newlyAddedInitialStocks);
        return mapSingleProductWithStats(saved, true);
    }

    public CatalogDtos.ProductResponseDto mapSingleProductWithStats(Product p, boolean includeAdminPayload) {
        return productStatsService.mapSingleProductWithStats(p, includeAdminPayload);
    }

    @Transactional
    public void deleteAdminProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        product.deactivate();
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

        StockImport stockImport = StockImport.createReceipt(
                "Nhập kho khởi tạo khi thêm sản phẩm",
                "Tồn kho đầu kỳ của sản phẩm " + savedProduct.getName() + " (" + savedProduct.getSkuPrefix() + ")",
                creatorEmail
        );

        for (PendingInitialStock pending : nonZero) {
            ProductVariant variant = pending.variant();
            variant.importStock(pending.quantity(), pending.unitCost());
            productVariantRepository.save(variant);

            StockImportItem importItem = StockImportItem.builder()
                    .variant(variant)
                    .quantity(pending.quantity())
                    .unitCost(pending.unitCost())
                    .build();
            stockImport.addItem(importItem);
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
            String draftCandidate = normalizeCandidateSku(product.getSkuPrefix() + "-DRAFT");
            Set<String> existingDraftSkus = new HashSet<>(
                    productVariantRepository.findExistingUpperSkusIn(Set.of(draftCandidate.toUpperCase(Locale.ROOT)))
            );
            String sku = ensureUniqueSku(draftCandidate, batchSkus, existingDraftSkus);
            BigDecimal defaultCost = ProductVariant.estimateDefaultCostPrice(resolvedBasePrice);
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

        List<PreparedVariantInput> preparedInputs = prepareVariantInputs(product.getSkuPrefix(), request.getVariants());
        Map<String, Color> colorsByLower = attributeService.resolveOrCreateColors(
                preparedInputs.stream().map(PreparedVariantInput::colorName).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new))
        );
        Map<String, Size> sizesByUpper = attributeService.resolveOrCreateSizes(
                preparedInputs.stream().map(PreparedVariantInput::sizeUpper).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new))
        );
        Set<String> candidateUpperSkus = preparedInputs.stream()
                .map(in -> in.normalizedCandidateSku().toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        Set<String> existingDbUpperSkus = candidateUpperSkus.isEmpty()
                ? new HashSet<>()
                : new HashSet<>(productVariantRepository.findExistingUpperSkusIn(candidateUpperSkus));

        Map<String, ProductColor> colorGroupMap = new LinkedHashMap<>();
        for (PreparedVariantInput in : preparedInputs) {
            CatalogDtos.AdminVariantPayloadDto vReq = in.payload();
            String colorName = in.colorName();

            ProductColor pc = colorGroupMap.computeIfAbsent(in.colorKey(), ck -> {
                Color color = colorsByLower.get(ck);
                ProductColor created = ProductColor.builder().color(color).isActive(true).build();
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    created.replaceImages(specificImgs);
                } else if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                    created.addUniqueImageUrl(vReq.getImage());
                } else if (!usesColorGalleries) {
                    created.replaceImages(fallbackImages);
                }
                product.addProductColor(created);
                return created;
            });

            pc.addUniqueImageUrl(vReq.getImage());

            Size size = sizesByUpper.get(in.sizeUpper());
            BigDecimal variantPrice = (vReq.getPrice() == null || vReq.getPrice().compareTo(BigDecimal.ZERO) <= 0)
                    ? resolvedBasePrice
                    : vReq.getPrice();
            BigDecimal variantCost = vReq.getCostPrice() == null
                    ? ProductVariant.estimateDefaultCostPrice(variantPrice)
                    : vReq.getCostPrice();

            ProductVariant variant = ProductVariant.builder()
                    .size(size)
                    .sku(ensureUniqueSku(in.normalizedCandidateSku(), batchSkus, existingDbUpperSkus))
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

        List<PreparedVariantInput> preparedInputs = prepareVariantInputs(product.getSkuPrefix(), request.getVariants());
        Map<String, Color> colorsByLower = attributeService.resolveOrCreateColors(
                preparedInputs.stream().map(PreparedVariantInput::colorName).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new))
        );
        Map<String, Size> sizesByUpper = attributeService.resolveOrCreateSizes(
                preparedInputs.stream().map(PreparedVariantInput::sizeUpper).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new))
        );
        Set<String> candidateUpperSkus = preparedInputs.stream()
                .map(in -> in.normalizedCandidateSku().toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        Set<String> existingDbUpperSkus = candidateUpperSkus.isEmpty()
                ? new HashSet<>()
                : new HashSet<>(productVariantRepository.findExistingUpperSkusIn(candidateUpperSkus));

        Map<String, ProductColor> resolvedColorsByKey = new LinkedHashMap<>();
        Set<String> activeColorKeysInRequest = new LinkedHashSet<>();
        Map<String, Set<Long>> keptVariantIdsByColor = new LinkedHashMap<>();
        Set<String> updatedColorImages = new LinkedHashSet<>();

        for (PreparedVariantInput in : preparedInputs) {
            CatalogDtos.AdminVariantPayloadDto vReq = in.payload();
            String colorName = in.colorName();
            String colorKey = in.colorKey();
            activeColorKeysInRequest.add(colorKey);
            Set<Long> keptIds = keptVariantIdsByColor.computeIfAbsent(colorKey, k -> new HashSet<>());

            ProductColor pc = resolvedColorsByKey.get(colorKey);
            if (pc == null) {
                pc = product.findColorByName(colorName).orElse(null);
            }
            if (pc == null) {
                Color color = colorsByLower.get(colorKey);
                pc = ProductColor.builder().color(color).isActive(true).build();
                List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                if (specificImgs != null && !specificImgs.isEmpty()) {
                    pc.replaceImages(specificImgs);
                } else if (vReq.getImage() != null && !vReq.getImage().isBlank()) {
                    pc.addUniqueImageUrl(vReq.getImage());
                } else if (!usesColorGalleries) {
                    pc.replaceImages(fallbackImages);
                }
                product.addProductColor(pc);
                resolvedColorsByKey.put(colorKey, pc);
                updatedColorImages.add(colorKey);
            } else {
                resolvedColorsByKey.put(colorKey, pc);
                if (!updatedColorImages.contains(colorKey)) {
                    updatedColorImages.add(colorKey);
                    pc.activate();
                    List<String> specificImgs = findColorImagesCaseInsensitive(request.getColorImages(), colorName);
                    if (specificImgs != null && !specificImgs.isEmpty()) {
                        pc.replaceImages(specificImgs);
                    } else if (usesColorGalleries && containsColorKeyCaseInsensitive(request.getColorImages(), colorName)) {
                        pc.clearImages();
                    } else if (!usesColorGalleries && pc.getImages().isEmpty() && !fallbackImages.isEmpty()) {
                        pc.replaceImages(fallbackImages);
                    }
                }
            }

            pc.addUniqueImageUrl(vReq.getImage());

            Size size = sizesByUpper.get(in.sizeUpper());
            String candidateSku = in.normalizedCandidateSku();
            ProductVariant matchedVariant = pc.findVariantByIdOrSizeName(vReq.getId(), size.getName()).orElse(null);

            BigDecimal variantPrice = (vReq.getPrice() == null || vReq.getPrice().compareTo(BigDecimal.ZERO) <= 0)
                    ? effectiveBasePrice
                    : vReq.getPrice();

            if (matchedVariant != null) {
                if (matchedVariant.getId() != null) {
                    keptIds.add(matchedVariant.getId());
                }
                String resolvedSku = !matchedVariant.getSku().equalsIgnoreCase(candidateSku)
                        ? ensureUniqueSku(candidateSku, batchSkus, existingDbUpperSkus)
                        : matchedVariant.getSku();
                if (matchedVariant.getSku().equalsIgnoreCase(candidateSku)) {
                    batchSkus.add(matchedVariant.getSku().toUpperCase(Locale.ROOT));
                }
                matchedVariant.updateIdentity(size, resolvedSku);
                matchedVariant.updateSellingPrice(variantPrice);
                if (vReq.getCostPrice() != null) {
                    matchedVariant.updateCostPrice(vReq.getCostPrice());
                } else if (matchedVariant.getCostPrice() == null) {
                    matchedVariant.updateCostPrice(ProductVariant.estimateDefaultCostPrice(variantPrice));
                }
            } else {
                BigDecimal variantCost = vReq.getCostPrice() == null
                        ? ProductVariant.estimateDefaultCostPrice(variantPrice)
                        : vReq.getCostPrice();
                ProductVariant createdVariant = ProductVariant.builder()
                        .size(size)
                        .sku(ensureUniqueSku(candidateSku, batchSkus, existingDbUpperSkus))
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

        // Batch-check historical references for all candidate removed variants (max 2 IN queries instead of 2*N)
        Set<Long> candidateRemovedVariantIds = new LinkedHashSet<>();
        for (ProductColor pc : product.getProductColors()) {
            String colorKey = pc.getColor().getName().toLowerCase(Locale.ROOT);
            if (!activeColorKeysInRequest.contains(colorKey)) {
                for (ProductVariant v : pc.getVariants()) {
                    if (v.getId() != null) {
                        candidateRemovedVariantIds.add(v.getId());
                    }
                }
            } else {
                Set<Long> keptIds = keptVariantIdsByColor.getOrDefault(colorKey, Set.of());
                for (ProductVariant ev : pc.getVariants()) {
                    if (ev.getId() != null && !keptIds.contains(ev.getId())) {
                        candidateRemovedVariantIds.add(ev.getId());
                    }
                }
            }
        }
        Set<Long> referencedVariantIds = findVariantIdsReferencedInHistory(candidateRemovedVariantIds);
        Set<Long> purgedVariantIds = new LinkedHashSet<>();

        // Clean up or deactivate colors and variants via encapsulated domain methods
        for (ProductColor pc : new ArrayList<>(product.getProductColors())) {
            String colorKey = pc.getColor().getName().toLowerCase(Locale.ROOT);

            if (!activeColorKeysInRequest.contains(colorKey)) {
                boolean hasHistory = pc.getVariants().stream()
                        .anyMatch(v -> v.getId() != null && referencedVariantIds.contains(v.getId()));
                if (!hasHistory) {
                    for (ProductVariant v : pc.getVariants()) {
                        if (v.getId() != null) {
                            purgedVariantIds.add(v.getId());
                        }
                    }
                    product.removeProductColor(pc);
                } else {
                    pc.deactivate();
                    for (ProductVariant v : pc.getVariants()) {
                        v.clearStockForDiscontinuedVariant();
                    }
                }
            } else {
                Set<Long> keptIds = keptVariantIdsByColor.getOrDefault(colorKey, Set.of());
                for (ProductVariant ev : new ArrayList<>(pc.getVariants())) {
                    if (ev.getId() != null && !keptIds.contains(ev.getId())) {
                        if (!referencedVariantIds.contains(ev.getId())) {
                            purgedVariantIds.add(ev.getId());
                            pc.removeVariant(ev);
                        } else {
                            ev.clearStockForDiscontinuedVariant();
                        }
                    }
                }
            }
        }

        if (!purgedVariantIds.isEmpty()) {
            eventPublisher.publishEvent(ProductVariantRemovedEvent.of(purgedVariantIds));
        }

        return newlyAddedStocks;
    }

    private List<PreparedVariantInput> prepareVariantInputs(
            String skuPrefix,
            List<CatalogDtos.AdminVariantPayloadDto> variantPayloads
    ) {
        List<PreparedVariantInput> prepared = new ArrayList<>(variantPayloads.size());
        int index = 1;
        for (CatalogDtos.AdminVariantPayloadDto vReq : variantPayloads) {
            Map<String, String> opts = vReq.getOptions() == null ? Map.of() : vReq.getOptions();
            String extractedColor = extractOptionValue(opts, "color");
            String colorName = ((extractedColor != null && !extractedColor.isBlank()) ? extractedColor : "Mặc định").trim();
            String colorKey = colorName.toLowerCase(Locale.ROOT);
            String extractedSize = extractOptionValue(opts, "size");
            String sizeUpper = ((extractedSize != null && !extractedSize.isBlank()) ? extractedSize : "Freesize")
                    .trim()
                    .toUpperCase(Locale.ROOT);

            String cleanedReqSku = SlugUtils.toSkuCode(vReq.getSku());
            String fallbackSku = SlugUtils.toSkuCode(skuPrefix + "-" + colorName + "-" + sizeUpper);
            String rawCandidate = cleanedReqSku.isBlank()
                    ? (fallbackSku.isBlank() ? skuPrefix + "-" + index : fallbackSku)
                    : cleanedReqSku;
            index++;

            prepared.add(new PreparedVariantInput(
                    vReq,
                    colorName,
                    colorKey,
                    sizeUpper,
                    normalizeCandidateSku(rawCandidate)
            ));
        }
        return prepared;
    }

    private Set<Long> findVariantIdsReferencedInHistory(Set<Long> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) {
            return Set.of();
        }
        Set<Long> referenced = new HashSet<>(orderItemRepository.findReferencedVariantIds(variantIds));
        referenced.addAll(stockImportItemRepository.findReferencedVariantIds(variantIds));
        return referenced;
    }

    private String normalizeCandidateSku(String candidate) {
        String clean = SlugUtils.toSkuCode(candidate);
        if (clean.isBlank()) {
            clean = "LX-" + (10000 + (System.currentTimeMillis() % 90000));
        }
        if (clean.length() > 32) {
            clean = clean.substring(0, 32).replaceAll("-+$", "");
        }
        return clean;
    }

    private String ensureUniqueSku(String normalizedCandidate, Set<String> batchSkus, Set<String> existingDbUpperSkus) {
        String clean = normalizeCandidateSku(normalizedCandidate);
        String upper = clean.toUpperCase(Locale.ROOT);
        if (!batchSkus.contains(upper) && !existingDbUpperSkus.contains(upper)) {
            batchSkus.add(upper);
            return clean;
        }
        int suffix = 2;
        while (true) {
            String next = clean + "-" + suffix;
            String nextUpper = next.toUpperCase(Locale.ROOT);
            if (!batchSkus.contains(nextUpper)
                    && !existingDbUpperSkus.contains(nextUpper)
                    && !productVariantRepository.existsBySkuIgnoreCase(next)) {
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
}
