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

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rich Domain Entity demonstrating OOP Encapsulation & GRASP Information Expert:
 * All stock, cost-price, and selling-price mutations live inside the entity with zero public setters.
 */
@Entity
@Table(name = "product_variants")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductVariant extends BaseEntity {

    private static final BigDecimal DEFAULT_COST_RATIO = new BigDecimal("0.55");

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

    @Column(name = "cost_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal costPrice = BigDecimal.ZERO;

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

    public static BigDecimal estimateDefaultCostPrice(BigDecimal sellingPrice) {
        if (sellingPrice == null || sellingPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return sellingPrice.multiply(DEFAULT_COST_RATIO).setScale(0, RoundingMode.HALF_UP);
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
        if (this.productColor != null && this.productColor.getProduct() != null) {
            return this.productColor.getProduct().applyDiscount(baseSellingPrice);
        }
        return baseSellingPrice;
    }

    public boolean isAvailableForSale() {
        if (this.productColor != null) {
            if (!this.productColor.isActive()) {
                return false;
            }
            Product owningProduct = this.productColor.getProduct();
            if (owningProduct != null && !owningProduct.isActive()) {
                return false;
            }
        }
        return true;
    }

    public void ensureAvailableForSale() {
        if (!isAvailableForSale()) {
            throw new BusinessException(ErrorCode.PRODUCT_STOPPED_BUSINESS);
        }
    }

    void assignToProductColor(ProductColor productColor) {
        this.productColor = productColor;
    }

    public void updateIdentity(Size newSize, String newSku) {
        if (newSize != null) {
            this.size = newSize;
        }
        if (newSku != null && !newSku.isBlank()) {
            this.sku = newSku.trim();
        }
    }

    public void updateSellingPrice(BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }
        this.price = newPrice;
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
        ensureAvailableForSale();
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
