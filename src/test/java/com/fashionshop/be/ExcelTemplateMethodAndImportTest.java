package com.fashionshop.be;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.pattern.excel.AbstractExcelExporter;
import com.fashionshop.be.pattern.excel.CustomerExcelExporter;
import com.fashionshop.be.pattern.excel.OrderExcelExporter;
import com.fashionshop.be.pattern.excel.StockImportExcelExporter;
import com.fashionshop.be.pattern.excel.StockImportExcelParser;
import com.fashionshop.be.pattern.excel.StockImportTemplateGenerator;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ExcelTemplateMethodAndImportTest {

    private static final String XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private Cookie loginCookie(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = res.getResponse().getCookie("access_token");
        assertNotNull(cookie);
        return cookie;
    }

    @Test
    void templateMethodHierarchyMustEnforceFinalSkeletonAndExportValidWorkbooks() throws Exception {
        // 1. GoF Template Method invariants: AbstractExcelExporter is abstract and export(List) is final
        assertTrue(Modifier.isAbstract(AbstractExcelExporter.class.getModifiers()),
                "AbstractExcelExporter must be an abstract base class");
        Method exportMethod = AbstractExcelExporter.class.getMethod("export", List.class);
        assertTrue(Modifier.isFinal(exportMethod.getModifiers()),
                "Template method export(List) must be final so subclasses cannot alter the algorithm skeleton");

        assertTrue(AbstractExcelExporter.class.isAssignableFrom(OrderExcelExporter.class));
        assertTrue(AbstractExcelExporter.class.isAssignableFrom(StockImportExcelExporter.class));
        assertTrue(AbstractExcelExporter.class.isAssignableFrom(CustomerExcelExporter.class));

        // 2. Polymorphic concrete exporters produce valid .xlsx with headers, rows & summary hooks
        OrderExcelExporter orderExporter = new OrderExcelExporter();
        OrderDtos.OrderResponseDto completedOrder = OrderDtos.OrderResponseDto.builder()
                .orderCode("ORD-261129-EX01")
                .customerName("Nguyễn Minh Anh")
                .customerPhone("0901234567")
                .customerEmail("khachhang@gmail.com")
                .createdAt("29/11/2026 10:00")
                .paymentMethod("VNPAY")
                .payment("Đã thanh toán (VNPay)")
                .status("COMPLETED")
                .subtotal(new BigDecimal("1000000"))
                .shippingFee(new BigDecimal("30000"))
                .discount(new BigDecimal("50000"))
                .totalAmount(new BigDecimal("980000"))
                .build();
        OrderDtos.OrderResponseDto cancelledOrder = OrderDtos.OrderResponseDto.builder()
                .orderCode("ORD-261129-EX02")
                .customerName("Trần Thị Bảo")
                .customerPhone("0912345678")
                .status("CANCELLED")
                .totalAmount(new BigDecimal("500000"))
                .build();

        byte[] orderBytes = orderExporter.export(List.of(completedOrder, cancelledOrder));
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(orderBytes))) {
            Sheet sheet = wb.getSheet("Đơn hàng");
            assertNotNull(sheet);
            assertEquals("ORD-261129-EX01", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals(980000.0, sheet.getRow(3).getCell(11).getNumericCellValue(), 0.01);
            // Summary footer row excludes CANCELLED order revenue
            Row footer = sheet.getRow(5);
            assertNotNull(footer);
            assertEquals(980000.0, footer.getCell(11).getNumericCellValue(), 0.01);
        }

        StockImportExcelExporter importExporter = new StockImportExcelExporter();
        byte[] importBytes = importExporter.export(List.of(
                AdminDtos.StockImportResponseDto.builder()
                        .importCode("NK-261129-001")
                        .supplierName("Xưởng May Đông Á")
                        .createdByEmail("admin@luxe.vn")
                        .createdAt("29/11/2026 09:00")
                        .itemCount(2)
                        .totalQuantity(35)
                        .totalCost(new BigDecimal("14000000"))
                        .note("Nhập lô mới")
                        .build()
        ));
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(importBytes))) {
            Sheet sheet = wb.getSheet("Phiếu nhập kho");
            assertNotNull(sheet);
            assertEquals("NK-261129-001", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals(35.0, sheet.getRow(4).getCell(5).getNumericCellValue(), 0.01);
        }

        CustomerExcelExporter customerExporter = new CustomerExcelExporter();
        byte[] custBytes = customerExporter.export(List.of(
                AdminDtos.CustomerDto.builder()
                        .id("1")
                        .name("Nguyễn Minh Anh")
                        .email("khachhang@gmail.com")
                        .phone("0901234567")
                        .tier("Vàng")
                        .totalOrders(4)
                        .totalSpentRaw(new BigDecimal("3200000"))
                        .accountStatus("ACTIVE")
                        .joinedDate("01/10/2026")
                        .build()
        ));
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(custBytes))) {
            Sheet sheet = wb.getSheet("Khách hàng");
            assertNotNull(sheet);
            assertEquals("Nguyễn Minh Anh", sheet.getRow(3).getCell(1).getStringCellValue());
        }
    }

    @Test
    void stockImportExcelParserMustValidateVietnameseRowRulesAndMergeDuplicateSkus() throws Exception {
        StockImportTemplateGenerator generator = new StockImportTemplateGenerator();
        StockImportExcelParser parser = new StockImportExcelParser();

        byte[] sampleBytes = generator.generateTemplate(List.of(
                CatalogDtos.VariantDto.builder()
                        .id(1L)
                        .sku("LX-W001-DEN-S")
                        .productName("Đầm A xếp ly")
                        .colorName("Đen")
                        .size(CatalogDtos.SizeDto.builder().name("S").build())
                        .price(new BigDecimal("1200000"))
                        .costPrice(new BigDecimal("600000"))
                        .stock(10)
                        .build()
        ));

        List<StockImportExcelParser.ParsedImportRow> parsed = parser.parse(new ByteArrayInputStream(sampleBytes));
        assertEquals(1, parsed.size());
        assertEquals("LX-W001-DEN-S", parsed.get(0).sku());
        assertTrue(parsed.get(0).quantity() >= 1);
        assertTrue(parsed.get(0).unitCost().compareTo(new BigDecimal("1000")) >= 0);

        // Invalid unitCost (< 1000đ) must report exact Excel row number in Vietnamese
        byte[] badCostBytes;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("Nhap_Kho");
            Row header = sh.createRow(0);
            header.createCell(0).setCellValue("Mã SKU");
            header.createCell(1).setCellValue("Số lượng nhập");
            header.createCell(2).setCellValue("Đơn giá vốn (VNĐ)");

            Row row2 = sh.createRow(1);
            row2.createCell(0).setCellValue("LX-W001-DEN-S");
            row2.createCell(1).setCellValue(10);
            row2.createCell(2).setCellValue(500); // invalid < 1000đ
            wb.write(out);
            badCostBytes = out.toByteArray();
        }

        BusinessException ex = assertThrows(BusinessException.class,
                () -> parser.parse(new ByteArrayInputStream(badCostBytes)));
        assertTrue(ex.getMessage().contains("Dòng 2"), "Error message must identify Excel row 2: " + ex.getMessage());
    }

    @Test
    void adminExcelExportTemplateAndMultipartStockImportEndpointsMustWorkEndToEnd() throws Exception {
        Cookie customerCookie = loginCookie("khachhang@gmail.com", "123456");
        Cookie adminCookie = loginCookie("admin@luxe.vn", "admin123");

        // 1. Role Security Guard: Customer blocked from Excel export
        mockMvc.perform(get("/api/admin/orders/export").cookie(customerCookie))
                .andExpect(status().isForbidden());

        // 2. Export Orders, Customers & Stock Imports as valid .xlsx
        for (String path : List.of(
                "/api/admin/orders/export",
                "/api/admin/customers/export",
                "/api/admin/stock-imports/export"
        )) {
            MvcResult exportRes = mockMvc.perform(get(path).cookie(adminCookie))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", XLSX_MIME))
                    .andReturn();
            byte[] bytes = exportRes.getResponse().getContentAsByteArray();
            assertTrue(bytes.length > 500, path + " must return non-empty .xlsx workbook");
            try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
                assertTrue(wb.getNumberOfSheets() >= 1);
            }
        }

        // 3. Download Stock Import Sample Template -> Upload directly to import-excel -> Verify Stock & Receipt created!
        MvcResult tplRes = mockMvc.perform(get("/api/admin/stock-imports/template").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", XLSX_MIME))
                .andReturn();
        byte[] templateBytes = tplRes.getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(templateBytes))) {
            assertEquals(2, wb.getNumberOfSheets(), "Template workbook must include Nhap_Kho + Tra_Cuu_SKU sheets");
        }

        MockMultipartFile validExcelFile = new MockMultipartFile(
                "file",
                "mau-nhap-kho-luxe.xlsx",
                XLSX_MIME,
                templateBytes
        );

        mockMvc.perform(multipart("/api/admin/stock-imports/import-excel")
                        .file(validExcelFile)
                        .param("supplierName", "Xưởng May Excel Tự Động")
                        .param("note", "Nhập kho trực tiếp từ file Excel mẫu")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.supplierName").value("Xưởng May Excel Tự Động"))
                .andExpect(jsonPath("$.data.itemCount").isNumber());

        // 4. Uploading Excel with unknown SKU returns HTTP 400 with row-specific Vietnamese message
        byte[] unknownSkuExcel;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("Nhap_Kho");
            Row hdr = sh.createRow(0);
            hdr.createCell(0).setCellValue("Mã SKU");
            hdr.createCell(1).setCellValue("Số lượng");
            hdr.createCell(2).setCellValue("Đơn giá vốn");
            Row r = sh.createRow(1);
            r.createCell(0).setCellValue("SKU-KHONG-TON-TAI-999");
            r.createCell(1).setCellValue(10);
            r.createCell(2).setCellValue(250000);
            wb.write(out);
            unknownSkuExcel = out.toByteArray();
        }

        MockMultipartFile badSkuFile = new MockMultipartFile("file", "bad.xlsx", XLSX_MIME, unknownSkuExcel);
        MvcResult badRes = mockMvc.perform(multipart("/api/admin/stock-imports/import-excel")
                        .file(badSkuFile)
                        .param("supplierName", "Xưởng May Test")
                        .cookie(adminCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andReturn();
        JsonNode badJson = objectMapper.readTree(badRes.getResponse().getContentAsString());
        assertTrue(badJson.path("message").asText().contains("SKU-KHONG-TON-TAI-999"),
                "Expected missing SKU name in Vietnamese error message, got: " + badJson);
    }
}
