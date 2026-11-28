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
@Table(name = "cart_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(nullable = false)
    private int quantity = 1;

    @Builder
    private CartItem(Cart cart, ProductVariant variant, Integer quantity) {
        int resolvedQuantity = quantity == null ? 1 : quantity;
        if (resolvedQuantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        this.cart = cart;
        this.variant = variant;
        this.quantity = resolvedQuantity;
    }

    void assignToCart(Cart cart) {
        this.cart = cart;
    }

    public void updateQuantityCapped(int requestedQuantity, int availableStock) {
        if (requestedQuantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        this.quantity = Math.min(Math.max(1, availableStock), requestedQuantity);
    }

    public void increaseQuantityCapped(int additionalQuantity, int availableStock) {
        if (additionalQuantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        this.quantity = Math.min(Math.max(1, availableStock), this.quantity + additionalQuantity);
    }

    public BigDecimal getLineTotal() {
        if (this.variant == null) {
            return BigDecimal.ZERO;
        }
        return this.variant.getEffectivePrice().multiply(BigDecimal.valueOf(this.quantity));
    }
}
