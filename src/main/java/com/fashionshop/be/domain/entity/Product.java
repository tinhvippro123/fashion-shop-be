package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "products")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

    private static final BigDecimal MIN_PUBLISH_PRICE = new BigDecimal("1000");

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, unique = true, length = 280)
    private String slug;

    @Column(name = "sku_prefix", length = 80)
    private String skuPrefix;

    @Column(length = 100)
    private String brand = "LUXE";

    @Column(name = "base_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal basePrice;

    @Column(name = "discount_percent", nullable = false)
    private int discountPercent = 0;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 255)
    private String material;

    @Column(name = "care_instructions", columnDefinition = "TEXT")
    private String careInstructions;

    @Column(name = "is_new", nullable = false)
    private boolean isNew = false;

    @Column(name = "is_best_seller", nullable = false)
    private boolean isBestSeller = false;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ProductColor> productColors = new ArrayList<>();

    @Builder
    private Product(
            Category category,
            String name,
            String slug,
            String skuPrefix,
            String brand,
            BigDecimal basePrice,
            Integer discountPercent,
            String description,
            String material,
            String careInstructions,
            Boolean isNew,
            Boolean isBestSeller,
            Boolean isActive
    ) {
        BigDecimal resolvedBasePrice = basePrice == null ? BigDecimal.ZERO : basePrice;
        int resolvedDiscount = discountPercent == null ? 0 : discountPercent;
        validateBasePrice(resolvedBasePrice);
        validateDiscountPercent(resolvedDiscount);

        this.category = category;
        this.name = name;
        this.slug = slug;
        this.skuPrefix = skuPrefix;
        this.brand = (brand == null || brand.isBlank()) ? "LUXE" : brand;
        this.basePrice = resolvedBasePrice;
        this.discountPercent = resolvedDiscount;
        this.description = description;
        this.material = material;
        this.careInstructions = careInstructions;
        this.isNew = Boolean.TRUE.equals(isNew);
        this.isBestSeller = Boolean.TRUE.equals(isBestSeller);
        this.isActive = isActive == null || isActive;
        this.productColors = new ArrayList<>();
    }

    private static void validateBasePrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }
    }

    private static void validateDiscountPercent(int discountPercent) {
        if (discountPercent < 0 || discountPercent > 100) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }
    }

    public void updateBasePrice(BigDecimal newBasePrice) {
        validateBasePrice(newBasePrice);
        this.basePrice = newBasePrice;
    }

    public void updateDiscountPercent(int newDiscountPercent) {
        validateDiscountPercent(newDiscountPercent);
        this.discountPercent = newDiscountPercent;
    }

    public void updateCatalogDetails(
            Category newCategory,
            String newName,
            String newBrand,
            String newSkuPrefix,
            String newDescription,
            String newMaterial,
            String newCareInstructions,
            Boolean newFlag,
            Boolean bestSellerFlag
    ) {
        if (newCategory != null) {
            this.category = newCategory;
        }
        if (newName != null && !newName.isBlank()) {
            this.name = newName.trim();
        }
        if (newBrand != null && !newBrand.isBlank()) {
            this.brand = newBrand.trim();
        }
        if (newSkuPrefix != null && !newSkuPrefix.isBlank()) {
            this.skuPrefix = newSkuPrefix.trim();
        }
        if (newDescription != null) {
            this.description = newDescription;
        }
        if (newMaterial != null) {
            this.material = newMaterial;
        }
        if (newCareInstructions != null) {
            this.careInstructions = newCareInstructions;
        }
        if (newFlag != null) {
            this.isNew = newFlag;
        }
        if (bestSellerFlag != null) {
            this.isBestSeller = bestSellerFlag;
        }
    }

    public void changePublishState(boolean active) {
        this.isActive = active;
    }

    public void deactivate() {
        this.isActive = false;
    }

    public void validateReadyForSale() {
        if (!this.isActive) {
            return;
        }
        if (this.basePrice == null || this.basePrice.compareTo(MIN_PUBLISH_PRICE) < 0) {
            throw new BusinessException(ErrorCode.PRODUCT_PRICE_REQUIRED);
        }
        boolean hasAnyImage = this.productColors.stream()
                .anyMatch(pc -> pc.getImages() != null && !pc.getImages().isEmpty());
        if (!hasAnyImage) {
            throw new BusinessException(ErrorCode.PRODUCT_IMAGES_REQUIRED);
        }
        List<ProductColor> activeColors = this.productColors.stream()
                .filter(ProductColor::isActive)
                .toList();
        boolean hasActiveVariants = activeColors.stream()
                .anyMatch(pc -> pc.getVariants() != null && !pc.getVariants().isEmpty());
        if (!hasActiveVariants) {
            throw new BusinessException(ErrorCode.PRODUCT_VARIANTS_REQUIRED);
        }
        boolean hasActiveColorWithoutImages = activeColors.stream()
                .anyMatch(pc -> pc.getImages() == null || pc.getImages().isEmpty());
        if (hasActiveColorWithoutImages) {
            throw new BusinessException(ErrorCode.PRODUCT_COLOR_IMAGES_REQUIRED);
        }
    }

    public List<ProductColor> getProductColors() {
        return Collections.unmodifiableList(this.productColors);
    }

    public Optional<ProductColor> findColorByName(String colorName) {
        if (colorName == null || colorName.isBlank()) {
            return Optional.empty();
        }
        String target = colorName.trim();
        return this.productColors.stream()
                .filter(pc -> pc.getColor() != null
                        && pc.getColor().getName() != null
                        && pc.getColor().getName().trim().equalsIgnoreCase(target))
                .findFirst();
    }

    public void addProductColor(ProductColor productColor) {
        productColor.assignToProduct(this);
        this.productColors.add(productColor);
    }

    public void removeProductColor(ProductColor productColor) {
        if (this.productColors.remove(productColor)) {
            productColor.assignToProduct(null);
        }
    }

    public BigDecimal applyDiscount(BigDecimal originalPrice) {
        if (originalPrice == null || originalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return originalPrice == null ? BigDecimal.ZERO : originalPrice;
        }
        if (this.discountPercent <= 0) {
            return originalPrice;
        }
        BigDecimal factor = BigDecimal.valueOf(100 - Math.min(this.discountPercent, 100));
        return originalPrice.multiply(factor).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
    }

    public BigDecimal getEffectivePrice() {
        return applyDiscount(this.basePrice);
    }

    public int getTotalStock() {
        return productColors.stream()
                .flatMap(pc -> pc.getVariants().stream())
                .mapToInt(ProductVariant::getStock)
                .sum();
    }
}
