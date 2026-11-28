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

@Entity
@Table(name = "order_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variant_id")
    private ProductVariant variant;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "product_slug", length = 280)
    private String productSlug;

    @Column(name = "product_name", nullable = false, length = 255)
    private String productName;

    @Column(name = "color_name", nullable = false, length = 80)
    private String colorName;

    @Column(name = "size_name", nullable = false, length = 30)
    private String sizeName;

    @Column(nullable = false, length = 120)
    private String sku;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "cost_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal costPrice = BigDecimal.ZERO;

    @Column(name = "total_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalPrice;

    @Builder
    private OrderItem(
            Order order,
            ProductVariant variant,
            Long productId,
            String productSlug,
            String productName,
            String colorName,
            String sizeName,
            String sku,
            String imageUrl,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal costPrice,
            BigDecimal totalPrice
    ) {
        if (quantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }
        if (costPrice != null && costPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_COST_PRICE);
        }
        if (totalPrice != null && totalPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }

        BigDecimal resolvedUnitPrice = unitPrice != null ? unitPrice : BigDecimal.ZERO;
        this.order = order;
        this.variant = variant;
        this.productId = productId;
        this.productSlug = productSlug;
        this.productName = productName;
        this.colorName = colorName;
        this.sizeName = sizeName;
        this.sku = sku;
        this.imageUrl = imageUrl;
        this.quantity = quantity;
        this.unitPrice = resolvedUnitPrice;
        this.costPrice = costPrice != null ? costPrice : BigDecimal.ZERO;
        // GRASP Information Expert: OrderItem computes its own line total when not explicitly overridden
        this.totalPrice = totalPrice != null
                ? totalPrice
                : resolvedUnitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    void assignToOrder(Order order) {
        this.order = order;
    }

    void releaseReservedStock() {
        if (this.variant != null) {
            this.variant.restoreStock(this.quantity);
        }
    }

    public BigDecimal getTotalCost() {
        BigDecimal resolvedCost = this.costPrice != null ? this.costPrice : BigDecimal.ZERO;
        return resolvedCost.multiply(BigDecimal.valueOf(this.quantity));
    }
}
