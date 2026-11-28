package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.domain.entity.StockImportItem;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.mapper.StockImportMapper;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.StockImportRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StockImportService {

    private final StockImportRepository stockImportRepository;
    private final ProductVariantRepository productVariantRepository;
    private final SecurityUtils securityUtils;
    private final StockImportMapper stockImportMapper;

    @Transactional(readOnly = true)
    public List<AdminDtos.StockImportResponseDto> getAllStockImports() {
        return stockImportRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(stockImportMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminDtos.StockImportResponseDto getStockImportById(Long id) {
        StockImport stockImport = stockImportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.STOCK_IMPORT_NOT_FOUND));
        return stockImportMapper.toDto(stockImport);
    }

    @Transactional
    public AdminDtos.StockImportResponseDto createStockImport(AdminDtos.CreateStockImportRequest request) {
        String creatorEmail = securityUtils.getCurrentUserOptional()
                .map(User::getEmail)
                .orElse("admin@luxe.vn");

        StockImport stockImport = StockImport.createReceipt(
                request.getSupplierName(),
                request.getNote(),
                creatorEmail
        );

        for (AdminDtos.StockImportItemRequest itemReq : request.getItems()) {
            ProductVariant variant = productVariantRepository.findByIdForUpdate(itemReq.getVariantId())
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VARIANT_NOT_FOUND));

            // OOP Encapsulation: ProductVariant updates stock/WAC; StockImportItem computes its own subtotal
            variant.importStock(itemReq.getQuantity(), itemReq.getUnitCost());
            productVariantRepository.save(variant);

            stockImport.addItem(StockImportItem.builder()
                    .variant(variant)
                    .quantity(itemReq.getQuantity())
                    .unitCost(itemReq.getUnitCost())
                    .build());
        }

        StockImport saved = stockImportRepository.save(stockImport);
        return stockImportMapper.toDto(saved);
    }
}

