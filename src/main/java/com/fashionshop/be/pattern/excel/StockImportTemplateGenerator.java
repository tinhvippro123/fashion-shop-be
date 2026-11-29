package com.fashionshop.be.pattern.excel;

import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * Generates a ready-to-use 2-sheet Excel (.xlsx) template for Warehouse Stock Imports:
 * - Sheet 1 ("Nhap_Kho"): 3-column import sheet pre-filled with sample SKUs from the live catalog.
 * - Sheet 2 ("Tra_Cuu_SKU"): full active SKU reference table so warehouse staff can copy exact SKU codes.
 */
@Component
public class StockImportTemplateGenerator {

    private static final BigDecimal DEFAULT_SAMPLE_COST = new BigDecimal("250000");

    public byte[] generateTemplate(List<CatalogDtos.VariantDto> variants) {
        List<CatalogDtos.VariantDto> safeVariants = variants == null ? Collections.emptyList() : variants;

        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            AbstractExcelExporter.ExcelCellWriter writer = new AbstractExcelExporter.ExcelCellWriter(wb);

            // Sheet 1: Nhap_Kho (Read by StockImportExcelParser)
            Sheet importSheet = wb.createSheet("Nhap_Kho");
            Row header = importSheet.createRow(0);
            header.setHeightInPoints(22f);
            writer.writeHeader(header, 0, "Mã SKU (*)");
            writer.writeHeader(header, 1, "Số lượng nhập (*)");
            writer.writeHeader(header, 2, "Đơn giá vốn VNĐ (*)");

            int sampleCount = Math.min(2, safeVariants.size());
            for (int i = 0; i < sampleCount; i++) {
                CatalogDtos.VariantDto v = safeVariants.get(i);
                Row row = importSheet.createRow(i + 1);
                row.setHeightInPoints(19f);
                BigDecimal sampleCost = (v.getCostPrice() != null && v.getCostPrice().compareTo(new BigDecimal("1000")) >= 0)
                        ? v.getCostPrice().setScale(0, java.math.RoundingMode.HALF_UP)
                        : DEFAULT_SAMPLE_COST;
                writer.writeText(row, 0, v.getSku());
                writer.writeInteger(row, 1, 10);
                writer.writeInteger(row, 2, sampleCost.longValue());
            }

            for (int c = 0; c < 3; c++) {
                importSheet.autoSizeColumn(c);
                importSheet.setColumnWidth(c, Math.max(6000, importSheet.getColumnWidth(c) + 1000));
            }

            // Sheet 2: Tra_Cuu_SKU (Catalog Reference Sheet)
            Sheet refSheet = wb.createSheet("Tra_Cuu_SKU");
            Row refHeader = refSheet.createRow(0);
            refHeader.setHeightInPoints(22f);
            List<String> refCols = List.of(
                    "Mã SKU", "Tên sản phẩm", "Màu sắc", "Kích cỡ", "Tồn kho hiện tại", "Giá vốn hiện tại (VNĐ)", "Giá bán (VNĐ)"
            );
            for (int c = 0; c < refCols.size(); c++) {
                writer.writeHeader(refHeader, c, refCols.get(c));
            }

            int rIdx = 1;
            for (CatalogDtos.VariantDto v : safeVariants) {
                Row r = refSheet.createRow(rIdx++);
                r.setHeightInPoints(18f);
                writer.writeText(r, 0, v.getSku());
                writer.writeText(r, 1, v.getProductName());
                writer.writeText(r, 2, v.getColorName());
                writer.writeText(r, 3, v.getSize() != null ? v.getSize().getName() : "");
                writer.writeInteger(r, 4, v.getStock());
                writer.writeCurrency(r, 5, v.getCostPrice());
                writer.writeCurrency(r, 6, v.getPrice());
            }

            for (int c = 0; c < refCols.size(); c++) {
                refSheet.autoSizeColumn(c);
                refSheet.setColumnWidth(c, Math.min(14000, Math.max(4000, refSheet.getColumnWidth(c) + 800)));
            }

            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.EXCEL_EXPORT_FAILED);
        }
    }
}
