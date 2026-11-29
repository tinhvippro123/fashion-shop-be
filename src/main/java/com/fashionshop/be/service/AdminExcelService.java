package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.pattern.excel.CustomerExcelExporter;
import com.fashionshop.be.pattern.excel.OrderExcelExporter;
import com.fashionshop.be.pattern.excel.StockImportExcelExporter;
import com.fashionshop.be.pattern.excel.StockImportExcelParser;
import com.fashionshop.be.pattern.excel.StockImportTemplateGenerator;
import com.fashionshop.be.repository.ProductVariantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single Responsibility Application Service for Admin Excel Import / Export:
 * Coordinates GoF Template Method exporters and parses warehouse stock import spreadsheets
 * while delegating inventory & weighted-average-cost updates to StockImportService.
 */
@Service
@RequiredArgsConstructor
public class AdminExcelService {

    private static final long MAX_EXCEL_BYTES = 5L * 1024 * 1024;

    private final OrderService orderService;
    private final AdminCustomerService adminCustomerService;
    private final StockImportService stockImportService;
    private final AdminProductService adminProductService;
    private final ProductVariantRepository productVariantRepository;
    private final OrderExcelExporter orderExcelExporter;
    private final CustomerExcelExporter customerExcelExporter;
    private final StockImportExcelExporter stockImportExcelExporter;
    private final StockImportTemplateGenerator stockImportTemplateGenerator;
    private final StockImportExcelParser stockImportExcelParser;

    @Transactional(readOnly = true)
    public byte[] exportOrdersExcel() {
        return orderExcelExporter.export(orderService.getAllAdminOrders());
    }

    @Transactional(readOnly = true)
    public byte[] exportCustomersExcel() {
        return customerExcelExporter.export(adminCustomerService.getAllCustomers());
    }

    @Transactional(readOnly = true)
    public byte[] exportStockImportsExcel() {
        return stockImportExcelExporter.export(stockImportService.getAllStockImports());
    }

    @Transactional(readOnly = true)
    public byte[] generateStockImportTemplate() {
        return stockImportTemplateGenerator.generateTemplate(adminProductService.getAllVariantsForImport());
    }

    @Transactional
    public AdminDtos.StockImportResponseDto importStockFromExcel(
            MultipartFile file,
            String supplierName,
            String note
    ) {
        String trimmedSupplier = supplierName == null ? "" : supplierName.trim();
        if (trimmedSupplier.length() < 2 || trimmedSupplier.length() > 100) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Tên nhà cung cấp phải từ 2 đến 100 ký tự");
        }
        String trimmedNote = note == null ? "" : note.trim();
        if (trimmedNote.length() > 300) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Ghi chú không vượt quá 300 ký tự");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Vui lòng chọn tệp Excel (.xlsx) để tải lên");
        }
        if (file.getSize() > MAX_EXCEL_BYTES) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE,
                    "Kích thước tệp Excel không được vượt quá 5MB");
        }
        String fileName = file.getOriginalFilename();
        if (fileName != null && !fileName.isBlank() && !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Chỉ hỗ trợ tệp định dạng Excel .xlsx");
        }

        List<StockImportExcelParser.ParsedImportRow> parsedRows;
        try (InputStream in = file.getInputStream()) {
            parsedRows = stockImportExcelParser.parse(in);
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Không thể đọc nội dung tệp Excel tải lên");
        }

        Set<String> requestedUpperSkus = parsedRows.stream()
                .map(r -> r.sku().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());

        Map<String, ProductVariant> variantsByUpperSku = new HashMap<>();
        for (ProductVariant pv : productVariantRepository.findAllWithDetailsByUpperSkuIn(requestedUpperSkus)) {
            if (pv.getSku() != null) {
                variantsByUpperSku.put(pv.getSku().toUpperCase(Locale.ROOT), pv);
            }
        }

        List<AdminDtos.StockImportItemRequest> itemRequests = new ArrayList<>(parsedRows.size());
        for (StockImportExcelParser.ParsedImportRow row : parsedRows) {
            ProductVariant variant = variantsByUpperSku.get(row.sku().toUpperCase(Locale.ROOT));
            if (variant == null) {
                throw new BusinessException(ErrorCode.VARIANT_NOT_FOUND,
                        "Mã SKU '" + row.sku() + "' không tồn tại trong hệ thống");
            }
            itemRequests.add(new AdminDtos.StockImportItemRequest(
                    variant.getId(),
                    row.quantity(),
                    row.unitCost()
            ));
        }

        String effectiveNote = trimmedNote.isEmpty()
                ? "Nhập kho từ tệp Excel (" + (fileName == null ? "xlsx" : fileName) + ")"
                : trimmedNote;

        return stockImportService.createStockImport(
                new AdminDtos.CreateStockImportRequest(trimmedSupplier, effectiveNote, itemRequests)
        );
    }
}
