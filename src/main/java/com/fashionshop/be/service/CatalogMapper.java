package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.VoucherStatus;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Single Responsibility Mapper:
 * Converts Catalog, Review, and Voucher domain entities into API response DTOs.
 */
@Component
@RequiredArgsConstructor
public class CatalogMapper {

    private final ProductRepository productRepository;
    private final ReviewRepository reviewRepository;
    private final OrderItemRepository orderItemRepository;

    public static String buildProductSlug(Product p) {
        if (p == null) return "";
        String baseSlug = p.getSlug() != null ? p.getSlug().trim() : "";
        if (p.getSkuPrefix() != null && !p.getSkuPrefix().isBlank()) {
            String cleanSku = p.getSkuPrefix().trim().toLowerCase().replaceAll("[^a-z0-9_-]", "");
            return baseSlug + "-ms-" + cleanSku;
        }
        return baseSlug;
    }

    public CatalogDtos.ProductResponseDto toProductDto(Product p, boolean includeAdminPayload) {
        Double avg = reviewRepository.findAverageRatingByProductId(p.getId());
        double avgRating = avg == null ? 5.0 : Math.round(avg * 10.0) / 10.0;
        int reviewCount = (int) reviewRepository.countByProductIdAndIsVisibleTrue(p.getId());
        Integer sold = orderItemRepository.findTotalSoldByProductId(p.getId(), OrderStatus.CANCELLED);
        int soldCount = sold != null ? sold : 0;
        return toProductDto(p, includeAdminPayload, avgRating, reviewCount, soldCount);
    }

    public CatalogDtos.ProductResponseDto toProductDto(
            Product p,
            boolean includeAdminPayload,
            double avgRating,
            int reviewCount,
            int soldCount
    ) {
        Set<String> allImages = new LinkedHashSet<>();
        Set<String> colorNames = new LinkedHashSet<>();
        Set<String> sizeNames = new LinkedHashSet<>();
        List<CatalogDtos.AdminVariantPayloadDto> adminVariants = new ArrayList<>();

        List<CatalogDtos.ProductColorDto> colorDtos = p.getProductColors().stream().map(pc -> {
            boolean isDraftPlaceholder = !pc.isActive()
                    && "Mặc định".equalsIgnoreCase(pc.getColor().getName())
                    && pc.getVariants().size() == 1
                    && pc.getVariants().get(0).getSku() != null
                    && pc.getVariants().get(0).getSku().endsWith("-DRAFT");

            boolean includeInAdminEditor = pc.isActive() && !isDraftPlaceholder;
            if (includeInAdminEditor) {
                colorNames.add(pc.getColor().getName());
            }

            List<CatalogDtos.ProductImageDto> imgs = pc.getImages().stream().map(img -> {
                if (pc.isActive() || isDraftPlaceholder) {
                    allImages.add(img.getImageUrl());
                }
                return CatalogDtos.ProductImageDto.builder()
                        .id(img.getId())
                        .imageUrl(img.getImageUrl())
                        .displayOrder(img.getDisplayOrder())
                        .build();
            }).toList();

            String primaryImg = imgs.isEmpty() ? null : imgs.get(0).getImageUrl();

            List<CatalogDtos.VariantDto> variants = pc.getVariants().stream()
                    .sorted(Comparator.comparingInt(v -> v.getSize() != null && v.getSize().getSortOrder() > 0 ? v.getSize().getSortOrder() : 999))
                    .map(v -> {
                        if (includeInAdminEditor) {
                            sizeNames.add(v.getSize().getName());
                            if (includeAdminPayload) {
                                Map<String, String> optMap = new LinkedHashMap<>();
                                optMap.put("Màu sắc", pc.getColor().getName());
                                optMap.put("Kích thước", v.getSize().getName());
                                adminVariants.add(CatalogDtos.AdminVariantPayloadDto.builder()
                                        .id(v.getId())
                                        .sku(v.getSku())
                                        .price(v.getPrice())
                                        .costPrice(v.getCostPrice())
                                        .stock(v.getStock())
                                        .options(optMap)
                                        .image(primaryImg)
                                        .build());
                            }
                        }
                        return CatalogDtos.VariantDto.builder()
                                .id(v.getId())
                                .sku(v.getSku())
                                .price(v.getPrice())
                                .costPrice(v.getCostPrice())
                                .stock(v.getStock())
                                .size(CatalogDtos.SizeDto.builder()
                                        .id(v.getSize().getId())
                                        .name(v.getSize().getName())
                                        .sortOrder(v.getSize().getSortOrder())
                                        .build())
                                .colorName(pc.getColor().getName())
                                .hexCode(pc.getColor().getHexCode())
                                .productId(p.getId())
                                .productName(p.getName())
                                .imageUrl(primaryImg)
                                .build();
                    }).toList();

            return CatalogDtos.ProductColorDto.builder()
                    .id(pc.getId())
                    .isActive(pc.isActive())
                    .color(CatalogDtos.ColorDto.builder()
                            .id(pc.getColor().getId())
                            .name(pc.getColor().getName())
                            .hexCode(pc.getColor().getHexCode())
                            .build())
                    .images(imgs)
                    .variants(variants)
                    .build();
        }).toList();

        Category cat = p.getCategory();
        CatalogDtos.CategorySimpleDto parentDto = cat.getParent() == null ? null :
                CatalogDtos.CategorySimpleDto.builder()
                        .id(cat.getParent().getId())
                        .name(cat.getParent().getName())
                        .slug(cat.getParent().getSlug())
                        .build();

        List<CatalogDtos.AdminOptionDto> adminOptions = new ArrayList<>();
        if (includeAdminPayload) {
            if (!colorNames.isEmpty()) {
                adminOptions.add(CatalogDtos.AdminOptionDto.builder().name("Màu sắc").values(new ArrayList<>(colorNames)).build());
            }
            if (!sizeNames.isEmpty()) {
                adminOptions.add(CatalogDtos.AdminOptionDto.builder().name("Kích thước").values(new ArrayList<>(sizeNames)).build());
            }
        }

        Map<String, List<String>> colorImagesMap = new LinkedHashMap<>();
        for (CatalogDtos.ProductColorDto pcDto : colorDtos) {
            if (pcDto.isActive() && pcDto.getColor() != null && pcDto.getColor().getName() != null) {
                List<String> imgUrls = pcDto.getImages().stream().map(CatalogDtos.ProductImageDto::getImageUrl).toList();
                colorImagesMap.put(pcDto.getColor().getName(), imgUrls);
            }
        }

        return CatalogDtos.ProductResponseDto.builder()
                .id(p.getId())
                .name(p.getName())
                .slug(buildProductSlug(p))
                .sku(p.getSkuPrefix())
                .brand(p.getBrand())
                .basePrice(p.getBasePrice())
                .effectivePrice(p.getEffectivePrice())
                .formattedPrice(SlugUtils.formatVnd(p.getEffectivePrice()))
                .discountPercent(p.getDiscountPercent())
                .description(p.getDescription())
                .material(p.getMaterial())
                .careInstructions(p.getCareInstructions())
                .isNew(p.isNew())
                .isBestSeller(p.isBestSeller())
                .isActive(p.isActive())
                .totalStock(p.getTotalStock())
                .sold(soldCount)
                .rating(avgRating)
                .reviewCount(reviewCount)
                .category(CatalogDtos.CategorySimpleDto.builder()
                        .id(cat.getId())
                        .name(cat.getName())
                        .slug(cat.getSlug())
                        .parent(parentDto)
                        .build())
                .productColors(colorDtos)
                .images(new ArrayList<>(allImages))
                .colorImages(colorImagesMap)
                .options(adminOptions)
                .adminVariants(adminVariants)
                .build();
    }

    public CatalogDtos.CategoryDto toCategoryTreeDto(Category c) {
        List<CatalogDtos.CategoryDto> children = c.getChildren().stream()
                .filter(Category::isActive)
                .map(this::toCategoryTreeDto)
                .toList();
        long directCount = productRepository.countByCategoryId(c.getId());
        long childSum = children.stream().mapToLong(CatalogDtos.CategoryDto::getProductCount).sum();
        return CatalogDtos.CategoryDto.builder()
                .id(String.valueOf(c.getId()))
                .numericId(c.getId())
                .parentId(c.getParent() == null ? null : c.getParent().getId())
                .parentName(c.getParent() == null ? null : c.getParent().getName())
                .name(c.getName())
                .slug(c.getSlug())
                .description(c.getDescription())
                .productCount(directCount + childSum)
                .isActive(c.isActive())
                .status(c.isActive() ? "Hoạt động" : "Ẩn")
                .children(children)
                .build();
    }

    public CatalogDtos.CategoryDto toCategoryFlatDto(Category c) {
        return CatalogDtos.CategoryDto.builder()
                .id(String.valueOf(c.getId()))
                .numericId(c.getId())
                .parentId(c.getParent() == null ? null : c.getParent().getId())
                .parentName(c.getParent() == null ? null : c.getParent().getName())
                .name(c.getName())
                .slug(c.getSlug())
                .description(c.getDescription())
                .productCount(productRepository.countByCategoryId(c.getId()))
                .isActive(c.isActive())
                .status(c.isActive() ? "Hoạt động" : "Ẩn")
                .children(List.of())
                .build();
    }

    public CatalogDtos.ReviewDto toReviewDto(Review r) {
        return CatalogDtos.ReviewDto.builder()
                .id(String.valueOf(r.getId()))
                .numericId(r.getId())
                .productId(String.valueOf(r.getProduct().getId()))
                .productName(r.getProduct().getName())
                .customerName(r.getUser().getFullName())
                .customerPhone(r.getUser().getPhone() == null ? "090***8899" : r.getUser().getPhone())
                .rating(r.getRating())
                .comment(r.getComment())
                .reply(r.getAdminReply())
                .isHidden(!r.isVisible())
                .createdAt(SlugUtils.formatDate(r.getCreatedAt()))
                .build();
    }

    public static OrderDtos.VoucherDto toVoucherDto(Voucher v) {
        LocalDateTime now = LocalDateTime.now();
        String uiStatus;
        if (v.getStatus() == VoucherStatus.CANCELLED) {
            uiStatus = "Đã hủy";
        } else if (v.getStatus() == VoucherStatus.EXPIRED
                || (v.getEndDate() != null && now.isAfter(v.getEndDate()))
                || (v.getUsageLimit() != null && v.getUsedCount() >= v.getUsageLimit())) {
            uiStatus = "Đã kết thúc";
        } else if (v.getStatus() == VoucherStatus.SCHEDULED
                || (v.getStartDate() != null && now.isBefore(v.getStartDate()))) {
            uiStatus = "Sắp diễn ra";
        } else {
            uiStatus = "Đang diễn ra";
        }

        String formattedDiscount = v.getDiscountType().name().equals("PERCENTAGE")
                ? v.getDiscountValue().stripTrailingZeros().toPlainString() + "%"
                  + (v.getMaxDiscountAmount() != null ? " (Tối đa " + SlugUtils.formatVnd(v.getMaxDiscountAmount()) + ")" : "")
                : SlugUtils.formatVnd(v.getDiscountValue());

        String qty = v.getUsageLimit() == null
                ? v.getUsedCount() + " / ∞"
                : v.getUsedCount() + " / " + v.getUsageLimit();

        return OrderDtos.VoucherDto.builder()
                .id(String.valueOf(v.getId()))
                .numericId(v.getId())
                .code(v.getCode())
                .name(v.getName())
                .discountType(v.getDiscountType().name())
                .discountValue(v.getDiscountValue())
                .minOrderValueRaw(v.getMinOrderValue())
                .maxDiscountAmount(v.getMaxDiscountAmount())
                .startDate(v.getStartDate())
                .endDate(v.getEndDate())
                .usageLimit(v.getUsageLimit())
                .usedCount(v.getUsedCount())
                .rawStatus(v.getStatus().name())
                .discountAmount(formattedDiscount)
                .minOrderValue(SlugUtils.formatVnd(v.getMinOrderValue()))
                .quantity(qty)
                .status(uiStatus)
                .duration(SlugUtils.formatDate(v.getStartDate()) + " - " + SlugUtils.formatDate(v.getEndDate()))
                .build();
    }
}
