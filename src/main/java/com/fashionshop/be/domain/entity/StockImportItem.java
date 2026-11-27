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
@Table(name = "stock_import_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockImportItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_import_id", nullable = false)
    private StockImport stockImport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitCost;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    @Builder
    private StockImportItem(
            StockImport stockImport,
            ProductVariant variant,
            int quantity,
            BigDecimal unitCost,
            BigDecimal subtotal
    ) {
        if (quantity <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        if (unitCost == null || unitCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_COST_PRICE);
        }
        if (subtotal != null && subtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_COST_PRICE);
        }

        this.stockImport = stockImport;
        this.variant = variant;
        this.quantity = quantity;
        this.unitCost = unitCost;
        // GRASP Information Expert: StockImportItem computes its own subtotal
        this.subtotal = subtotal != null
                ? subtotal
                : unitCost.multiply(BigDecimal.valueOf(quantity));
    }

    void assignToStockImport(StockImport stockImport) {
        this.stockImport = stockImport;
    }
}
