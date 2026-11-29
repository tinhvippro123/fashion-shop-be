package com.fashionshop.be.pattern.excel;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/**
 * GoF Template Method Pattern:
 * Defines the invariant algorithm skeleton for generating styled LUXE Fashion Excel (.xlsx) reports
 * while deferring report metadata, row mapping, and optional summary footers to concrete subclasses.
 */
public abstract class AbstractExcelExporter<T> {

    private static final DateTimeFormatter EXPORT_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public final byte[] export(List<T> items) {
        List<T> safeItems = items == null ? Collections.emptyList() : items;
        List<String> cols = headers();
        int colCount = Math.max(1, cols.size());

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet(sheetName());
            ExcelCellWriter writer = new ExcelCellWriter(workbook);

            // Step 1: Title Banner (Row 0) & Subtitle Timestamp (Row 1)
            Row titleRow = sheet.createRow(0);
            titleRow.setHeightInPoints(26f);
            writer.writeTitle(titleRow, 0, reportTitle());
            if (colCount > 1) {
                sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colCount - 1));
            }

            Row subRow = sheet.createRow(1);
            subRow.setHeightInPoints(18f);
            writer.writeSubtitle(subRow, 0,
                    "Thời gian xuất báo cáo: " + LocalDateTime.now().format(EXPORT_TIME_FMT) + " — Hệ thống LUXE Fashion");
            if (colCount > 1) {
                sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, colCount - 1));
            }

            // Step 2: Column Headers (Row 2)
            Row headerRow = sheet.createRow(2);
            headerRow.setHeightInPoints(22f);
            for (int c = 0; c < cols.size(); c++) {
                writer.writeHeader(headerRow, c, cols.get(c));
            }

            // Step 3: Primitive Operation — Data Rows (Row 3+)
            int rowIndex = 3;
            for (T item : safeItems) {
                Row row = sheet.createRow(rowIndex++);
                row.setHeightInPoints(19f);
                writeRow(row, item, writer);
            }

            // Step 4: Hook Operation — Optional Summary Footer
            writeSummaryFooter(sheet, rowIndex, safeItems, writer);

            // Step 5: Auto-fit columns within clean visual bounds
            for (int c = 0; c < cols.size(); c++) {
                sheet.autoSizeColumn(c);
                int clamped = Math.min(14000, Math.max(3600, sheet.getColumnWidth(c) + 700));
                sheet.setColumnWidth(c, clamped);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.EXCEL_EXPORT_FAILED);
        }
    }

    protected abstract String sheetName();

    protected abstract String reportTitle();

    protected abstract List<String> headers();

    protected abstract void writeRow(Row row, T item, ExcelCellWriter writer);

    /**
     * Hook method: subclasses may override to append a totals/summary row at the bottom of the sheet.
     */
    protected void writeSummaryFooter(Sheet sheet, int nextRowIndex, List<T> items, ExcelCellWriter writer) {
        // Default no-op hook
    }

    public static final class ExcelCellWriter {
        private final CellStyle titleStyle;
        private final CellStyle subtitleStyle;
        private final CellStyle headerStyle;
        private final CellStyle textStyle;
        private final CellStyle integerStyle;
        private final CellStyle currencyStyle;
        private final CellStyle footerLabelStyle;
        private final CellStyle footerIntegerStyle;
        private final CellStyle footerCurrencyStyle;

        public ExcelCellWriter(Workbook wb) {
            DataFormat fmt = wb.createDataFormat();

            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleFont.setColor(IndexedColors.WHITE.getIndex());

            this.titleStyle = wb.createCellStyle();
            this.titleStyle.setFont(titleFont);
            this.titleStyle.setFillForegroundColor(IndexedColors.GREY_80_PERCENT.getIndex());
            this.titleStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            this.titleStyle.setAlignment(HorizontalAlignment.LEFT);
            this.titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            Font subFont = wb.createFont();
            subFont.setItalic(true);
            subFont.setFontHeightInPoints((short) 10);
            subFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());

            this.subtitleStyle = wb.createCellStyle();
            this.subtitleStyle.setFont(subFont);
            this.subtitleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setFontHeightInPoints((short) 10);

            this.headerStyle = wb.createCellStyle();
            this.headerStyle.setFont(headerFont);
            this.headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            this.headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            this.headerStyle.setAlignment(HorizontalAlignment.CENTER);
            this.headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(this.headerStyle);

            this.textStyle = wb.createCellStyle();
            this.textStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(this.textStyle);

            this.integerStyle = wb.createCellStyle();
            this.integerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            this.integerStyle.setAlignment(HorizontalAlignment.RIGHT);
            this.integerStyle.setDataFormat(fmt.getFormat("#,##0"));
            applyThinBorders(this.integerStyle);

            this.currencyStyle = wb.createCellStyle();
            this.currencyStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            this.currencyStyle.setAlignment(HorizontalAlignment.RIGHT);
            this.currencyStyle.setDataFormat(fmt.getFormat("#,##0 \"đ\""));
            applyThinBorders(this.currencyStyle);

            Font boldFont = wb.createFont();
            boldFont.setBold(true);

            this.footerLabelStyle = wb.createCellStyle();
            this.footerLabelStyle.setFont(boldFont);
            this.footerLabelStyle.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            this.footerLabelStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            applyThinBorders(this.footerLabelStyle);

            this.footerIntegerStyle = wb.createCellStyle();
            this.footerIntegerStyle.setFont(boldFont);
            this.footerIntegerStyle.setAlignment(HorizontalAlignment.RIGHT);
            this.footerIntegerStyle.setDataFormat(fmt.getFormat("#,##0"));
            this.footerIntegerStyle.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            this.footerIntegerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            applyThinBorders(this.footerIntegerStyle);

            this.footerCurrencyStyle = wb.createCellStyle();
            this.footerCurrencyStyle.setFont(boldFont);
            this.footerCurrencyStyle.setAlignment(HorizontalAlignment.RIGHT);
            this.footerCurrencyStyle.setDataFormat(fmt.getFormat("#,##0 \"đ\""));
            this.footerCurrencyStyle.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            this.footerCurrencyStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            applyThinBorders(this.footerCurrencyStyle);
        }

        private static void applyThinBorders(CellStyle style) {
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }

        public void writeTitle(Row row, int col, String value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? "" : value);
            cell.setCellStyle(titleStyle);
        }

        public void writeSubtitle(Row row, int col, String value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? "" : value);
            cell.setCellStyle(subtitleStyle);
        }

        public void writeHeader(Row row, int col, String value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? "" : value);
            cell.setCellStyle(headerStyle);
        }

        public void writeText(Row row, int col, String value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? "" : value);
            cell.setCellStyle(textStyle);
        }

        public void writeInteger(Row row, int col, long value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value);
            cell.setCellStyle(integerStyle);
        }

        public void writeCurrency(Row row, int col, BigDecimal value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? 0.0 : value.doubleValue());
            cell.setCellStyle(currencyStyle);
        }

        public void writeFooterLabel(Row row, int col, String value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? "" : value);
            cell.setCellStyle(footerLabelStyle);
        }

        public void writeFooterInteger(Row row, int col, long value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value);
            cell.setCellStyle(footerIntegerStyle);
        }

        public void writeFooterCurrency(Row row, int col, BigDecimal value) {
            Cell cell = row.createCell(col);
            cell.setCellValue(value == null ? 0.0 : value.doubleValue());
            cell.setCellStyle(footerCurrencyStyle);
        }
    }
}
