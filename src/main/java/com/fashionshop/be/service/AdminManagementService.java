package com.fashionshop.be.service;

import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Admin Portal Facade (GoF Facade Pattern & SRP):
 * Provides a single unified administrative boundary for AdminController while delegating Dashboard Analytics,
 * Category, Attribute, Product, Stock Import (ERP), Order, Voucher, Customer, and Review responsibilities
 * to dedicated single-responsibility services.
 */
@Service
@RequiredArgsConstructor
public class AdminManagementService {

    private final AnalyticsService analyticsService;
    private final CategoryService categoryService;
    private final AttributeService attributeService;
    private final AdminProductService adminProductService;
    private final StockImportService stockImportService;
    private final OrderService orderService;
    private final AdminVoucherService adminVoucherService;
    private final AdminCustomerService adminCustomerService;
    private final ReviewService reviewService;
    private final AdminExcelService adminExcelService;

    // ================== ANALYTICS & DASHBOARD ==================

    @Transactional(readOnly = true)
    public AdminDtos.DashboardResponseDto getDashboardAndReports() {
        return analyticsService.getDashboardAndReports();
    }

    // ================== CATEGORIES & OPTIONS ==================

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getAllCategoriesFlat() {
        return categoryService.getAllCategoriesFlat();
    }

    @Transactional
    public CatalogDtos.CategoryDto createCategory(CatalogDtos.CategoryUpsertRequest request) {
        return categoryService.createCategory(request);
    }

    @Transactional
    public CatalogDtos.CategoryDto updateCategory(Long id, CatalogDtos.CategoryUpsertRequest request) {
        return categoryService.updateCategory(id, request);
    }

    @Transactional
    public void deleteCategory(Long id) {
        categoryService.deleteCategory(id);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.OptionSuggestionsDto getOptionSuggestions() {
        return attributeService.getOptionSuggestions();
    }

    // ================== COLORS & SIZES ==================

    @Transactional(readOnly = true)
    public List<CatalogDtos.ColorDto> getAllColors() {
        return attributeService.getAllColors();
    }

    @Transactional
    public CatalogDtos.ColorDto createColor(CatalogDtos.ColorDto dto) {
        return attributeService.createColor(dto);
    }

    @Transactional
    public CatalogDtos.ColorDto updateColor(Long id, CatalogDtos.ColorDto dto) {
        return attributeService.updateColor(id, dto);
    }

    @Transactional
    public void deleteColor(Long id) {
        attributeService.deleteColor(id);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.SizeDto> getAllSizes() {
        return attributeService.getAllSizes();
    }

    @Transactional
    public CatalogDtos.SizeDto createSize(CatalogDtos.SizeDto dto) {
        return attributeService.createSize(dto);
    }

    @Transactional
    public CatalogDtos.SizeDto updateSize(Long id, CatalogDtos.SizeDto dto) {
        return attributeService.updateSize(id, dto);
    }

    @Transactional
    public void deleteSize(Long id) {
        attributeService.deleteSize(id);
    }

    // ================== PRODUCTS & VARIANTS ==================

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> getAllAdminProducts() {
        return adminProductService.getAllAdminProducts();
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto getProductById(Long id) {
        return adminProductService.getProductById(id);
    }

    @Transactional
    public CatalogDtos.ProductResponseDto createAdminProduct(CatalogDtos.AdminProductUpsertRequest request) {
        return adminProductService.createAdminProduct(request);
    }

    @Transactional
    public CatalogDtos.ProductResponseDto updateAdminProduct(Long id, CatalogDtos.AdminProductUpsertRequest request) {
        return adminProductService.updateAdminProduct(id, request);
    }

    @Transactional
    public void deleteAdminProduct(Long id) {
        adminProductService.deleteAdminProduct(id);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.VariantDto> getAllVariantsForImport() {
        return adminProductService.getAllVariantsForImport();
    }

    // ================== STOCK IMPORTS (NHẬP KHO) ==================

    @Transactional(readOnly = true)
    public List<AdminDtos.StockImportResponseDto> getAllStockImports() {
        return stockImportService.getAllStockImports();
    }

    @Transactional(readOnly = true)
    public AdminDtos.StockImportResponseDto getStockImportById(Long id) {
        return stockImportService.getStockImportById(id);
    }

    @Transactional
    public AdminDtos.StockImportResponseDto createStockImport(AdminDtos.CreateStockImportRequest request) {
        return stockImportService.createStockImport(request);
    }

    // ================== ORDERS ==================

    @Transactional(readOnly = true)
    public List<OrderDtos.OrderResponseDto> getAllAdminOrders() {
        return orderService.getAllAdminOrders();
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponseDto getAdminOrderDetail(String idOrCode) {
        return orderService.getAdminOrderDetail(idOrCode);
    }

    @Transactional
    public OrderDtos.OrderResponseDto updateAdminOrderStatus(String idOrCode, OrderDtos.UpdateOrderStatusRequest request) {
        return orderService.updateAdminOrderStatus(idOrCode, request);
    }

    // ================== VOUCHERS ==================

    @Transactional(readOnly = true)
    public List<OrderDtos.VoucherDto> getAllVouchers() {
        return adminVoucherService.getAllVouchers();
    }

    @Transactional
    public OrderDtos.VoucherDto createVoucher(OrderDtos.VoucherUpsertRequest request) {
        return adminVoucherService.createVoucher(request);
    }

    @Transactional
    public OrderDtos.VoucherDto updateVoucher(Long id, OrderDtos.VoucherUpsertRequest request) {
        return adminVoucherService.updateVoucher(id, request);
    }

    @Transactional
    public OrderDtos.VoucherDto changeVoucherAction(Long id, String action) {
        return adminVoucherService.changeVoucherAction(id, action);
    }

    // ================== CUSTOMERS ==================

    @Transactional(readOnly = true)
    public List<AdminDtos.CustomerDto> getAllCustomers() {
        return adminCustomerService.getAllCustomers();
    }

    @Transactional(readOnly = true)
    public AdminDtos.CustomerDto getCustomerDetail(Long id) {
        return adminCustomerService.getCustomerDetail(id);
    }

    @Transactional
    public AdminDtos.CustomerDto toggleCustomerStatus(Long id, String status) {
        return adminCustomerService.toggleCustomerStatus(id, status);
    }

    // ================== REVIEWS ==================

    @Transactional(readOnly = true)
    public List<CatalogDtos.ReviewDto> getAllReviews() {
        return reviewService.getAllReviews();
    }

    @Transactional
    public CatalogDtos.ReviewDto replyReview(Long id, String reply) {
        return reviewService.replyReview(id, reply);
    }

    @Transactional
    public CatalogDtos.ReviewDto toggleReviewVisibility(Long id) {
        return reviewService.toggleReviewVisibility(id);
    }

    @Transactional
    public void deleteReview(Long id) {
        reviewService.deleteReview(id);
    }

    // ================== EXCEL IMPORT / EXPORT ==================

    @Transactional(readOnly = true)
    public byte[] exportOrdersExcel() {
        return adminExcelService.exportOrdersExcel();
    }

    @Transactional(readOnly = true)
    public byte[] exportCustomersExcel() {
        return adminExcelService.exportCustomersExcel();
    }

    @Transactional(readOnly = true)
    public byte[] exportStockImportsExcel() {
        return adminExcelService.exportStockImportsExcel();
    }

    @Transactional(readOnly = true)
    public byte[] generateStockImportTemplate() {
        return adminExcelService.generateStockImportTemplate();
    }

    @Transactional
    public AdminDtos.StockImportResponseDto importStockFromExcel(
            org.springframework.web.multipart.MultipartFile file,
            String supplierName,
            String note
    ) {
        return adminExcelService.importStockFromExcel(file, supplierName, note);
    }
}
