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
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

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

    @Setter(AccessLevel.NONE)
    @Column(name = "base_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal basePrice;

    @Setter(AccessLevel.NONE)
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
    @Setter(AccessLevel.NONE)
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

    public List<ProductColor> getProductColors() {
        return Collections.unmodifiableList(this.productColors);
    }

    public void addProductColor(ProductColor productColor) {
        productColor.setProduct(this);
        this.productColors.add(productColor);
    }

    public void removeProductColor(ProductColor productColor) {
        if (this.productColors.remove(productColor)) {
            productColor.setProduct(null);
        }
    }

    public BigDecimal getEffectivePrice() {
        if (basePrice == null) {
            return BigDecimal.ZERO;
        }
        if (discountPercent <= 0) {
            return basePrice;
        }
        BigDecimal factor = BigDecimal.valueOf(100 - Math.min(discountPercent, 100))
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        return basePrice.multiply(factor).setScale(0, RoundingMode.HALF_UP);
    }

    public int getTotalStock() {
        return productColors.stream()
                .flatMap(pc -> pc.getVariants().stream())
                .mapToInt(ProductVariant::getStock)
                .sum();
    }
}
