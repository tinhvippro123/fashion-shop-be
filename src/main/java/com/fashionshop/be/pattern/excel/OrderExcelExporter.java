package com.fashionshop.be.pattern.excel;

import com.fashionshop.be.dto.OrderDtos;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class OrderExcelExporter extends AbstractExcelExporter<OrderDtos.OrderResponseDto> {

    @Override
    protected String sheetName() {
        return "Đơn hàng";
    }

    @Override
    protected String reportTitle() {
        return "BÁO CÁO DANH SÁCH ĐƠN HÀNG — LUXE FASHION";
    }

    @Override
    protected List<String> headers() {
        return List.of(
                "Mã đơn hàng",
                "Khách hàng",
                "Số điện thoại",
                "Email",
                "Ngày đặt",
                "Phương thức TT",
                "TT Thanh toán",
                "Trạng thái đơn",
                "Tạm tính (VNĐ)",
                "Phí giao (VNĐ)",
                "Giảm giá (VNĐ)",
                "Tổng thanh toán (VNĐ)"
        );
    }

    @Override
    protected void writeRow(Row row, OrderDtos.OrderResponseDto item, ExcelCellWriter writer) {
        String code = item.getOrderCode() != null ? item.getOrderCode() : item.getId();
        writer.writeText(row, 0, code);
        writer.writeText(row, 1, item.getCustomerName());
        writer.writeText(row, 2, item.getCustomerPhone());
        writer.writeText(row, 3, item.getCustomerEmail());
        writer.writeText(row, 4, item.getCreatedAt() != null ? item.getCreatedAt() : item.getDate());
        writer.writeText(row, 5, item.getPaymentMethod());
        writer.writeText(row, 6, item.getPayment());
        writer.writeText(row, 7, translateOrderStatus(item.getStatus()));
        writer.writeCurrency(row, 8, item.getSubtotal());
        writer.writeCurrency(row, 9, item.getShippingFee());
        writer.writeCurrency(row, 10, item.getDiscount());
        writer.writeCurrency(row, 11, item.getTotalAmount());
    }

    @Override
    protected void writeSummaryFooter(
            Sheet sheet,
            int nextRowIndex,
            List<OrderDtos.OrderResponseDto> items,
            ExcelCellWriter writer
    ) {
        if (items.isEmpty()) {
            return;
        }
        BigDecimal netRevenue = items.stream()
                .filter(o -> !"CANCELLED".equalsIgnoreCase(o.getStatus()))
                .map(o -> o.getTotalAmount() == null ? BigDecimal.ZERO : o.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Row footer = sheet.createRow(nextRowIndex);
        footer.setHeightInPoints(21f);
        for (int c = 0; c < 11; c++) {
            writer.writeFooterLabel(footer, c, c == 0 ? "TỔNG DOANH THU ĐƠN HỢP LỆ (KHÔNG TÍNH ĐƠN HỦY)" : "");
        }
        writer.writeFooterCurrency(footer, 11, netRevenue);
    }

    private static String translateOrderStatus(String status) {
        if (status == null) {
            return "";
        }
        return switch (status.toUpperCase()) {
            case "PENDING" -> "Chờ xác nhận";
            case "PROCESSING" -> "Đang chuẩn bị";
            case "SHIPPING" -> "Đang giao hàng";
            case "COMPLETED" -> "Hoàn thành";
            case "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }
}
