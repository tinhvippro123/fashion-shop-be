package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "stock_imports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockImport extends BaseEntity {

    @Column(name = "import_code", nullable = false, unique = true, length = 60)
    private String importCode;

    @Column(name = "supplier_name", nullable = false, length = 180)
    private String supplierName;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "total_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCost = BigDecimal.ZERO;

    @Column(name = "created_by_email", nullable = false, length = 180)
    private String createdByEmail;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "stockImport", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<StockImportItem> items = new ArrayList<>();

    @Builder
    private StockImport(String importCode, String supplierName, String note, String createdByEmail) {
        this.importCode = importCode;
        this.supplierName = supplierName;
        this.note = note;
        this.createdByEmail = createdByEmail;
        this.totalCost = BigDecimal.ZERO;
        this.items = new ArrayList<>();
    }

    public static String generateImportCode(LocalDateTime timestamp) {
        LocalDateTime effective = timestamp != null ? timestamp : LocalDateTime.now();
        return "NK-" + effective.format(DateTimeFormatter.ofPattern("yyMMdd"))
                + "-" + (1000 + (System.currentTimeMillis() % 9000));
    }

    public static StockImport createReceipt(String supplierName, String note, String createdByEmail) {
        if (supplierName == null || supplierName.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        String resolvedCreator = (createdByEmail == null || createdByEmail.isBlank())
                ? "admin@luxe.vn"
                : createdByEmail.trim();
        return StockImport.builder()
                .importCode(generateImportCode(LocalDateTime.now()))
                .supplierName(supplierName.trim())
                .note(note)
                .createdByEmail(resolvedCreator)
                .build();
    }

    public List<StockImportItem> getItems() {
        return Collections.unmodifiableList(this.items);
    }

    public void addItem(StockImportItem item) {
        item.assignToStockImport(this);
        this.items.add(item);
        recalculateTotalCost();
    }

    public void recalculateTotalCost() {
        this.totalCost = this.items.stream()
                .map(StockImportItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
