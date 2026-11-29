package com.fashionshop.be.controller;

import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.dto.response.ApiResponse;
import com.fashionshop.be.service.AdminManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminManagementService adminManagementService;

    // ================== ANALYTICS & DASHBOARD ==================

    @GetMapping("/dashboard")
    public ApiResponse<AdminDtos.DashboardResponseDto> getDashboard() {
        return ApiResponse.ok(adminManagementService.getDashboardAndReports());
    }

    // ================== CATEGORIES & OPTIONS ==================

    @GetMapping("/categories")
    public ApiResponse<List<CatalogDtos.CategoryDto>> getCategories() {
        return ApiResponse.ok(adminManagementService.getAllCategoriesFlat());
    }

    @PostMapping("/categories")
    public ApiResponse<CatalogDtos.CategoryDto> createCategory(
            @Valid @RequestBody CatalogDtos.CategoryUpsertRequest request
    ) {
        return ApiResponse.ok("Tạo danh mục thành công", adminManagementService.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<CatalogDtos.CategoryDto> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody CatalogDtos.CategoryUpsertRequest request
    ) {
        return ApiResponse.ok("Cập nhật danh mục thành công", adminManagementService.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        adminManagementService.deleteCategory(id);
        return ApiResponse.ok("Đã xóa danh mục", null);
    }

    @GetMapping("/options/suggestions")
    public ApiResponse<CatalogDtos.OptionSuggestionsDto> getOptionSuggestions() {
        return ApiResponse.ok(adminManagementService.getOptionSuggestions());
    }

    // ================== COLORS & SIZES ==================

    @GetMapping("/colors")
    public ApiResponse<List<CatalogDtos.ColorDto>> getColors() {
        return ApiResponse.ok(adminManagementService.getAllColors());
    }

    @PostMapping("/colors")
    public ApiResponse<CatalogDtos.ColorDto> createColor(@Valid @RequestBody CatalogDtos.ColorDto dto) {
        return ApiResponse.ok("Đã thêm màu sắc thành công", adminManagementService.createColor(dto));
    }

    @PutMapping("/colors/{id}")
    public ApiResponse<CatalogDtos.ColorDto> updateColor(@PathVariable Long id, @Valid @RequestBody CatalogDtos.ColorDto dto) {
        return ApiResponse.ok("Đã cập nhật màu sắc", adminManagementService.updateColor(id, dto));
    }

    @DeleteMapping("/colors/{id}")
    public ApiResponse<Void> deleteColor(@PathVariable Long id) {
        adminManagementService.deleteColor(id);
        return ApiResponse.ok("Đã xóa màu sắc", null);
    }

    @GetMapping("/sizes")
    public ApiResponse<List<CatalogDtos.SizeDto>> getSizes() {
        return ApiResponse.ok(adminManagementService.getAllSizes());
    }

    @PostMapping("/sizes")
    public ApiResponse<CatalogDtos.SizeDto> createSize(@Valid @RequestBody CatalogDtos.SizeDto dto) {
        return ApiResponse.ok("Đã thêm kích thước thành công", adminManagementService.createSize(dto));
    }

    @PutMapping("/sizes/{id}")
    public ApiResponse<CatalogDtos.SizeDto> updateSize(@PathVariable Long id, @Valid @RequestBody CatalogDtos.SizeDto dto) {
        return ApiResponse.ok("Đã cập nhật kích thước", adminManagementService.updateSize(id, dto));
    }

    @DeleteMapping("/sizes/{id}")
    public ApiResponse<Void> deleteSize(@PathVariable Long id) {
        adminManagementService.deleteSize(id);
        return ApiResponse.ok("Đã xóa kích thước", null);
    }

    // ================== PRODUCTS & VARIANTS ==================

    @GetMapping("/products")
    public ApiResponse<List<CatalogDtos.ProductResponseDto>> getProducts() {
        return ApiResponse.ok(adminManagementService.getAllAdminProducts());
    }

    @GetMapping("/products/{id}")
    public ApiResponse<CatalogDtos.ProductResponseDto> getProductById(@PathVariable Long id) {
        return ApiResponse.ok(adminManagementService.getProductById(id));
    }

    @PostMapping("/products")
    public ApiResponse<CatalogDtos.ProductResponseDto> createProduct(
            @Valid @RequestBody CatalogDtos.AdminProductUpsertRequest request
    ) {
        return ApiResponse.ok("Đã lưu sản phẩm thành công", adminManagementService.createAdminProduct(request));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<CatalogDtos.ProductResponseDto> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody CatalogDtos.AdminProductUpsertRequest request
    ) {
        return ApiResponse.ok("Đã cập nhật sản phẩm thành công", adminManagementService.updateAdminProduct(id, request));
    }

    @DeleteMapping("/products/{id}")
    public ApiResponse<Void> deleteProduct(@PathVariable Long id) {
        adminManagementService.deleteAdminProduct(id);
        return ApiResponse.ok("Đã ẩn sản phẩm", null);
    }

    @GetMapping("/variants")
    public ApiResponse<List<CatalogDtos.VariantDto>> getAllVariants() {
        return ApiResponse.ok(adminManagementService.getAllVariantsForImport());
    }

    // ================== STOCK IMPORTS (NHẬP KHO) ==================

    @GetMapping("/stock-imports")
    public ApiResponse<List<AdminDtos.StockImportResponseDto>> getStockImports() {
        return ApiResponse.ok(adminManagementService.getAllStockImports());
    }

    @GetMapping("/stock-imports/{id}")
    public ApiResponse<AdminDtos.StockImportResponseDto> getStockImportDetail(@PathVariable Long id) {
        return ApiResponse.ok(adminManagementService.getStockImportById(id));
    }

    @PostMapping("/stock-imports")
    public ApiResponse<AdminDtos.StockImportResponseDto> createStockImport(
            @Valid @RequestBody AdminDtos.CreateStockImportRequest request
    ) {
        return ApiResponse.ok("Tạo phiếu nhập kho và cập nhật tồn kho thành công",
                adminManagementService.createStockImport(request));
    }

    // ================== ORDERS ==================

    @GetMapping("/orders")
    public ApiResponse<List<OrderDtos.OrderResponseDto>> getOrders() {
        return ApiResponse.ok(adminManagementService.getAllAdminOrders());
    }

    @GetMapping("/orders/{idOrCode}")
    public ApiResponse<OrderDtos.OrderResponseDto> getOrderDetail(@PathVariable String idOrCode) {
        return ApiResponse.ok(adminManagementService.getAdminOrderDetail(idOrCode));
    }

    @PutMapping("/orders/{idOrCode}/status")
    public ApiResponse<OrderDtos.OrderResponseDto> updateOrderStatus(
            @PathVariable String idOrCode,
            @Valid @RequestBody OrderDtos.UpdateOrderStatusRequest request
    ) {
        return ApiResponse.ok("Cập nhật trạng thái đơn hàng thành công",
                adminManagementService.updateAdminOrderStatus(idOrCode, request));
    }

    // ================== VOUCHERS ==================

    @GetMapping("/vouchers")
    public ApiResponse<List<OrderDtos.VoucherDto>> getVouchers() {
        return ApiResponse.ok(adminManagementService.getAllVouchers());
    }

    @PostMapping("/vouchers")
    public ApiResponse<OrderDtos.VoucherDto> createVoucher(
            @Valid @RequestBody OrderDtos.VoucherUpsertRequest request
    ) {
        return ApiResponse.ok("Tạo mã giảm giá thành công", adminManagementService.createVoucher(request));
    }

    @PutMapping("/vouchers/{id}")
    public ApiResponse<OrderDtos.VoucherDto> updateVoucher(
            @PathVariable Long id,
            @Valid @RequestBody OrderDtos.VoucherUpsertRequest request
    ) {
        return ApiResponse.ok("Cập nhật mã giảm giá thành công", adminManagementService.updateVoucher(id, request));
    }

    @PutMapping("/vouchers/{id}/action")
    public ApiResponse<OrderDtos.VoucherDto> voucherAction(
            @PathVariable Long id,
            @RequestBody(required = false) OrderDtos.VoucherActionRequest body
    ) {
        String action = (body == null || body.getAction() == null) ? "" : body.getAction();
        return ApiResponse.ok("Đã cập nhật trạng thái mã giảm giá",
                adminManagementService.changeVoucherAction(id, action));
    }

    // ================== CUSTOMERS ==================

    @GetMapping("/customers")
    public ApiResponse<List<AdminDtos.CustomerDto>> getCustomers() {
        return ApiResponse.ok(adminManagementService.getAllCustomers());
    }

    @GetMapping("/customers/{id}")
    public ApiResponse<AdminDtos.CustomerDto> getCustomerDetail(@PathVariable Long id) {
        return ApiResponse.ok(adminManagementService.getCustomerDetail(id));
    }

    @PutMapping("/customers/{id}/status")
    public ApiResponse<AdminDtos.CustomerDto> updateCustomerStatus(
            @PathVariable Long id,
            @RequestBody(required = false) AdminDtos.UpdateCustomerStatusRequest body
    ) {
        String status = (body == null || body.getStatus() == null) ? "ACTIVE" : body.getStatus();
        return ApiResponse.ok("Cập nhật trạng thái khách hàng thành công",
                adminManagementService.toggleCustomerStatus(id, status));
    }

    // ================== REVIEWS ==================

    @GetMapping("/reviews")
    public ApiResponse<List<CatalogDtos.ReviewDto>> getReviews() {
        return ApiResponse.ok(adminManagementService.getAllReviews());
    }

    @PutMapping("/reviews/{id}/reply")
    public ApiResponse<CatalogDtos.ReviewDto> replyReview(
            @PathVariable Long id,
            @Valid @RequestBody AdminDtos.ReplyTextRequest request
    ) {
        return ApiResponse.ok("Đã gửi phản hồi đánh giá", adminManagementService.replyReview(id, request.getReply()));
    }

    @PutMapping("/reviews/{id}/visibility")
    public ApiResponse<CatalogDtos.ReviewDto> toggleReviewVisibility(@PathVariable Long id) {
        return ApiResponse.ok("Đã cập nhật hiển thị đánh giá", adminManagementService.toggleReviewVisibility(id));
    }

    @DeleteMapping("/reviews/{id}")
    public ApiResponse<Void> deleteReview(@PathVariable Long id) {
        adminManagementService.deleteReview(id);
        return ApiResponse.ok("Đã xóa đánh giá", null);
    }

    // ================== EXCEL IMPORT / EXPORT ==================

    @GetMapping("/orders/export")
    public org.springframework.http.ResponseEntity<byte[]> exportOrdersExcel() {
        return buildExcelAttachment("bao-cao-don-hang-luxe.xlsx", adminManagementService.exportOrdersExcel());
    }

    @GetMapping("/customers/export")
    public org.springframework.http.ResponseEntity<byte[]> exportCustomersExcel() {
        return buildExcelAttachment("danh-sach-khach-hang-luxe.xlsx", adminManagementService.exportCustomersExcel());
    }

    @GetMapping("/stock-imports/export")
    public org.springframework.http.ResponseEntity<byte[]> exportStockImportsExcel() {
        return buildExcelAttachment("bao-cao-nhap-kho-luxe.xlsx", adminManagementService.exportStockImportsExcel());
    }

    @GetMapping("/stock-imports/template")
    public org.springframework.http.ResponseEntity<byte[]> downloadStockImportTemplate() {
        return buildExcelAttachment("mau-nhap-kho-luxe.xlsx", adminManagementService.generateStockImportTemplate());
    }

    @PostMapping(value = "/stock-imports/import-excel", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AdminDtos.StockImportResponseDto> importStockFromExcel(
            @org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @org.springframework.web.bind.annotation.RequestParam("supplierName") String supplierName,
            @org.springframework.web.bind.annotation.RequestParam(value = "note", required = false) String note
    ) {
        return ApiResponse.ok(
                "Nhập kho từ tệp Excel và cập nhật giá vốn bình quân thành công",
                adminManagementService.importStockFromExcel(file, supplierName, note)
        );
    }

    private static org.springframework.http.ResponseEntity<byte[]> buildExcelAttachment(String fileName, byte[] bytes) {
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(org.springframework.http.MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(bytes.length)
                .body(bytes);
    }
}
