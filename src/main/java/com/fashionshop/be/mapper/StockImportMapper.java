package com.fashionshop.be.mapper;

import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.service.SlugUtils;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Pure Single Responsibility Mapper:
 * Converts StockImport ERP domain aggregates into API response DTOs with zero Repository dependencies.
 */
@Component
public class StockImportMapper {

    public AdminDtos.StockImportResponseDto toDto(StockImport si) {
        List<AdminDtos.StockImportItemDto> items = si.getItems().stream()
                .map(item -> {
                    ProductVariant v = item.getVariant();
                    ProductColor pc = v.getProductColor();
                    return AdminDtos.StockImportItemDto.builder()
                            .id(item.getId())
                            .variantId(v.getId())
                            .sku(v.getSku())
                            .productName(pc.getProduct().getName())
                            .colorName(pc.getColor().getName())
                            .sizeName(v.getSize().getName())
                            .quantity(item.getQuantity())
                            .unitCost(item.getUnitCost())
                            .subtotal(item.getSubtotal())
                            .currentStock(v.getStock())
                            .build();
                })
                .toList();

        int totalQty = items.stream().mapToInt(AdminDtos.StockImportItemDto::getQuantity).sum();
        return AdminDtos.StockImportResponseDto.builder()
                .id(si.getId())
                .importCode(si.getImportCode())
                .supplierName(si.getSupplierName())
                .note(si.getNote())
                .totalCost(si.getTotalCost())
                .formattedTotalCost(SlugUtils.formatVnd(si.getTotalCost()))
                .createdByEmail(si.getCreatedByEmail())
                .createdAt(SlugUtils.formatDateTime(si.getCreatedAt()))
                .totalQuantity(totalQty)
                .itemCount(items.size())
                .items(items)
                .build();
    }
}
