package com.fashionshop.be.pattern.excel;

import com.fashionshop.be.dto.AdminDtos;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class StockImportExcelExporter extends AbstractExcelExporter<AdminDtos.StockImportResponseDto> {

    @Override
    protected String sheetName() {
        return "Phiếu nhập kho";
    }

    @Override
    protected String reportTitle() {
        return "BÁO CÁO LỊCH SỬ PHIẾU NHẬP KHO — LUXE FASHION";
    }

    @Override
    protected List<String> headers() {
        return List.of(
                "Mã phiếu nhập",
                "Nhà cung cấp",
                "Người lập phiếu",
                "Thời gian nhập",
                "Số dòng SKU",
                "Tổng SL nhập",
                "Tổng giá trị nhập (VNĐ)",
                "Ghi chú"
        );
    }

    @Override
    protected void writeRow(Row row, AdminDtos.StockImportResponseDto item, ExcelCellWriter writer) {
        writer.writeText(row, 0, item.getImportCode());
        writer.writeText(row, 1, item.getSupplierName());
        writer.writeText(row, 2, item.getCreatedByEmail());
        writer.writeText(row, 3, item.getCreatedAt());
        writer.writeInteger(row, 4, item.getItemCount());
        writer.writeInteger(row, 5, item.getTotalQuantity());
        writer.writeCurrency(row, 6, item.getTotalCost());
        writer.writeText(row, 7, item.getNote());
    }

    @Override
    protected void writeSummaryFooter(
            Sheet sheet,
            int nextRowIndex,
            List<AdminDtos.StockImportResponseDto> items,
            ExcelCellWriter writer
    ) {
        if (items.isEmpty()) {
            return;
        }
        long totalUnits = items.stream().mapToLong(AdminDtos.StockImportResponseDto::getTotalQuantity).sum();
        BigDecimal totalCost = items.stream()
                .map(i -> i.getTotalCost() == null ? BigDecimal.ZERO : i.getTotalCost())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Row footer = sheet.createRow(nextRowIndex);
        footer.setHeightInPoints(21f);
        for (int c = 0; c < 5; c++) {
            writer.writeFooterLabel(footer, c, c == 0 ? "TỔNG CỘNG NHẬP KHO" : "");
        }
        writer.writeFooterInteger(footer, 5, totalUnits);
        writer.writeFooterCurrency(footer, 6, totalCost);
        writer.writeFooterLabel(footer, 7, "");
    }
}
