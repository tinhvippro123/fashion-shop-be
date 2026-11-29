package com.fashionshop.be.pattern.excel;

import com.fashionshop.be.dto.AdminDtos;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CustomerExcelExporter extends AbstractExcelExporter<AdminDtos.CustomerDto> {

    @Override
    protected String sheetName() {
        return "Khách hàng";
    }

    @Override
    protected String reportTitle() {
        return "DANH SÁCH KHÁCH HÀNG THÀNH VIÊN — LUXE FASHION";
    }

    @Override
    protected List<String> headers() {
        return List.of(
                "Mã KH",
                "Họ và tên",
                "Email",
                "Số điện thoại",
                "Hạng thành viên",
                "Tổng số đơn",
                "Tổng chi tiêu (VNĐ)",
                "Trạng thái",
                "Ngày tham gia"
        );
    }

    @Override
    protected void writeRow(Row row, AdminDtos.CustomerDto item, ExcelCellWriter writer) {
        writer.writeText(row, 0, item.getId());
        writer.writeText(row, 1, item.getName());
        writer.writeText(row, 2, item.getEmail());
        writer.writeText(row, 3, item.getPhone());
        writer.writeText(row, 4, item.getTier());
        writer.writeInteger(row, 5, item.getTotalOrders());
        writer.writeCurrency(row, 6, item.getTotalSpentRaw());
        writer.writeText(row, 7, "BANNED".equalsIgnoreCase(item.getAccountStatus()) ? "Đã khóa" : "Hoạt động");
        writer.writeText(row, 8, item.getJoinedDate());
    }
}
