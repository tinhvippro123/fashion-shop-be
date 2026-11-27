package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rich Domain Entity demonstrating OOP Encapsulation & GRASP Information Expert:
 * All stock, cost-price mutations, and effective selling price calculations live inside the entity.
 */
@Entity
@Table(name = "product_variants")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductVariant extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_color_id", nullable = false)
    private ProductColor productColor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "size_id", nullable = false)
    private Size size;

    @Column(nullable = false, unique = true, length = 120)
    private String sku;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    @Setter(AccessLevel.NONE)
    @Column(name = "cost_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal costPrice = BigDecimal.ZERO;

    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private int stock = 0;

    @Builder
    private ProductVariant(
            ProductColor productColor,
            Size size,
            String sku,
            BigDecimal price,
            BigDecimal costPrice,
            Integer stock
    ) {
        BigDecimal resolvedPrice = price == null ? BigDecimal.ZERO : price;
        BigDecimal resolvedCost = costPrice == null ? BigDecimal.ZERO : costPrice;
        int resolvedStock = stock == null ? 0 : stock;

        if (resolvedPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }
        if (resolvedCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_COST_PRICE);
        }
        if (resolvedStock < 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }

        this.productColor = productColor;
        this.size = size;
        this.sku = sku;
        this.price = resolvedPrice;
        this.costPrice = resolvedCost;
        this.stock = resolvedStock;
    }

    public BigDecimal getBaseSellingPrice() {
        if (this.price != null && this.price.compareTo(BigDecimal.ZERO) > 0) {
            return this.price;
        }
        if (this.productColor != null && this.productColor.getProduct() != null
                && this.productColor.getProduct().getBasePrice() != null) {
            return this.productColor.getProduct().getBasePrice();
        }
        return BigDecimal.ZERO;
    }

    public BigDecimal getEffectivePrice() {
        BigDecimal baseSellingPrice = getBaseSellingPrice();
        int discountPercent = (this.productColor != null && this.productColor.getProduct() != null)
                ? this.productColor.getProduct().getDiscountPercent()
                : 0;
        if (discountPercent <= 0) {
            return baseSellingPrice;
        }
        BigDecimal factor = BigDecimal.valueOf(100 - Math.min(discountPercent, 100));
        return baseSellingPrice.multiply(factor).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
    }

    public void updateCostPrice(BigDecimal newCostPrice) {
        if (newCostPrice == null || newCostPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_COST_PRICE);
        }
        this.costPrice = newCostPrice;
    }

    public void clearStockForDiscontinuedVariant() {
        this.stock = 0;
    }

    public void importStock(int quantity, BigDecimal unitCost) {
        if (quantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        if (unitCost == null || unitCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_COST_PRICE);
        }

        BigDecimal currentTotalValue = (this.costPrice == null ? BigDecimal.ZERO : this.costPrice)
                .multiply(BigDecimal.valueOf(Math.max(this.stock, 0)));
        BigDecimal incomingValue = unitCost.multiply(BigDecimal.valueOf(quantity));
        int newStock = Math.max(this.stock, 0) + quantity;

        this.costPrice = currentTotalValue.add(incomingValue)
                .divide(BigDecimal.valueOf(newStock), 2, RoundingMode.HALF_UP);
        this.stock = newStock;
    }

    public void deductStock(int quantity) {
        if (quantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        if (this.stock < quantity) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_STOCK);
        }
        this.stock -= quantity;
    }

    public void restoreStock(int quantity) {
        if (quantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        this.stock += quantity;
    }
}
