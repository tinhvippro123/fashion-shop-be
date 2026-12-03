package com.fashionshop.be.pattern.excel;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Single Responsibility Parser & Validator for Warehouse Stock Import Excel (.xlsx) files:
 * Enforces Vietnamese ERP rules (valid ASCII SKU, integer quantity 1..10.000, integer VNĐ unitCost 1.000đ..100.000.000đ)
 * with exact Excel row-number error reporting.
 */
@Component
public class StockImportExcelParser {

    private static final BigDecimal MIN_UNIT_COST = new BigDecimal("1000");
    private static final BigDecimal MAX_UNIT_COST = new BigDecimal("100000000");

    public record ParsedImportRow(String sku, int quantity, BigDecimal unitCost) {
    }

    public List<ParsedImportRow> parse(InputStream inputStream) {
        if (inputStream == null) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID, "Vui lòng chọn tệp Excel (.xlsx) để nhập kho");
        }

        try (Workbook wb = WorkbookFactory.create(inputStream)) {
            if (wb.getNumberOfSheets() == 0) {
                throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID, "Tệp Excel không chứa trang tính nào");
            }

            Sheet sheet = wb.getSheet("Nhap_Kho");
            if (sheet == null) {
                sheet = wb.getSheetAt(0);
            }

            DataFormatter formatter = new DataFormatter(Locale.US);
            Map<String, ParsedImportRow> mergedBySku = new LinkedHashMap<>();

            int lastRow = sheet.getLastRowNum();
            for (int r = 1; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (isRowBlank(row, formatter)) {
                    continue;
                }
                int excelRowNum = r + 1;

                String rawSku = readStringCell(row.getCell(0), formatter);
                if (rawSku.isEmpty()) {
                    throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                            "Dòng " + excelRowNum + ": Mã SKU không được để trống");
                }
                String normalizedSku = rawSku.toUpperCase(Locale.ROOT);
                if (normalizedSku.length() > 35 || !normalizedSku.matches("^[A-Z0-9_-]+$")) {
                    throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                            "Dòng " + excelRowNum + ": Mã SKU '" + rawSku + "' không đúng định dạng (chỉ gồm chữ không dấu, số, '-' hoặc '_')");
                }

                BigDecimal qtyDecimal = readIntegerDecimal(row.getCell(1), formatter, excelRowNum, "Số lượng nhập");
                int qty = qtyDecimal.intValueExact();
                if (qty < 1 || qty > 10000) {
                    throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                            "Dòng " + excelRowNum + ": Số lượng nhập phải từ 1 đến 10.000 (nhận được: " + qty + ")");
                }

                BigDecimal unitCost = readIntegerDecimal(row.getCell(2), formatter, excelRowNum, "Đơn giá vốn");
                if (unitCost.compareTo(MIN_UNIT_COST) < 0 || unitCost.compareTo(MAX_UNIT_COST) > 0) {
                    throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                            "Dòng " + excelRowNum + ": Đơn giá vốn phải từ 1.000đ đến 100.000.000đ");
                }

                ParsedImportRow existing = mergedBySku.get(normalizedSku);
                if (existing == null) {
                    mergedBySku.put(normalizedSku, new ParsedImportRow(normalizedSku, qty, unitCost));
                } else {
                    int combinedQty = existing.quantity() + qty;
                    if (combinedQty > 10000) {
                        throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                                "Dòng " + excelRowNum + ": Tổng số lượng cộng dồn của SKU '" + normalizedSku + "' vượt quá 10.000");
                    }
                    BigDecimal totalPrev = existing.unitCost().multiply(BigDecimal.valueOf(existing.quantity()));
                    BigDecimal totalAdd = unitCost.multiply(BigDecimal.valueOf(qty));
                    BigDecimal weightedCost = totalPrev.add(totalAdd)
                            .divide(BigDecimal.valueOf(combinedQty), 0, RoundingMode.HALF_UP);
                    mergedBySku.put(normalizedSku, new ParsedImportRow(normalizedSku, combinedQty, weightedCost));
                }
            }

            if (mergedBySku.isEmpty()) {
                throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                        "Tệp Excel chưa có dòng dữ liệu nhập kho nào (vui lòng điền từ dòng số 2)");
            }
            if (mergedBySku.size() > 200) {
                throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                        "Mỗi phiếu nhập Excel tối đa 200 mã SKU");
            }

            return new ArrayList<>(mergedBySku.values());
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Tệp tải lên không đúng định dạng Excel (.xlsx) hoặc bị hỏng");
        }
    }

    private static boolean isRowBlank(Row row, DataFormatter formatter) {
        if (row == null) {
            return true;
        }
        for (int c = 0; c < 3; c++) {
            if (!readStringCell(row.getCell(c), formatter).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static String readStringCell(Cell cell, DataFormatter formatter) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return "";
        }
        return formatter.formatCellValue(cell).trim();
    }

    private static BigDecimal readIntegerDecimal(
            Cell cell,
            DataFormatter formatter,
            int excelRowNum,
            String label
    ) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Dòng " + excelRowNum + ": " + label + " không được để trống");
        }

        try {
            BigDecimal val;
            if (cell.getCellType() == CellType.NUMERIC) {
                val = BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros();
            } else {
                String raw = formatter.formatCellValue(cell)
                        .replace("đ", "")
                        .replace("₫", "")
                        .replace(",", "")
                        .replace(" ", "")
                        .trim();
                if (raw.isEmpty()) {
                    throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                            "Dòng " + excelRowNum + ": " + label + " không được để trống");
                }
                val = new BigDecimal(raw).stripTrailingZeros();
            }

            if (val.scale() > 0) {
                throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                        "Dòng " + excelRowNum + ": " + label + " phải là số nguyên (không chứa phần thập phân)");
            }
            return val.setScale(0, RoundingMode.UNNECESSARY);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.EXCEL_IMPORT_INVALID,
                    "Dòng " + excelRowNum + ": " + label + " phải là số nguyên hợp lệ");
        }
    }
}
