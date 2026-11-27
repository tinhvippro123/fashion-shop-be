package com.fashionshop.be.domain.entity;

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
        this.category = category;
        this.name = name;
        this.slug = slug;
        this.skuPrefix = skuPrefix;
        this.brand = (brand == null || brand.isBlank()) ? "LUXE" : brand;
        this.basePrice = basePrice;
        this.discountPercent = discountPercent == null ? 0 : discountPercent;
        this.description = description;
        this.material = material;
        this.careInstructions = careInstructions;
        this.isNew = Boolean.TRUE.equals(isNew);
        this.isBestSeller = Boolean.TRUE.equals(isBestSeller);
        this.isActive = isActive == null || isActive;
        this.productColors = new ArrayList<>();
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
