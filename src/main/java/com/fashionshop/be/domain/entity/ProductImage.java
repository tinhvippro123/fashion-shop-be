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

@Entity
@Table(name = "product_images")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductImage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_color_id", nullable = false)
    private ProductColor productColor;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Builder
    private ProductImage(ProductColor productColor, String imageUrl, Integer displayOrder) {
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        int resolvedOrder = displayOrder == null ? 0 : displayOrder;
        if (resolvedOrder < 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.productColor = productColor;
        this.imageUrl = imageUrl.trim();
        this.displayOrder = resolvedOrder;
    }

    void assignToProductColor(ProductColor productColor) {
        this.productColor = productColor;
    }

    public int getSortOrder() {
        return this.displayOrder;
    }

    public static class ProductImageBuilder {
        public ProductImageBuilder sortOrder(int sortOrder) {
            return this.displayOrder(sortOrder);
        }
    }
}

