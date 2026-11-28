package com.fashionshop.be.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

public class AdminDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockImportItemRequest {
        @NotNull(message = "Vui lòng chọn biến thể sản phẩm")
        private Long variantId;

        @Min(value = 1, message = "Số lượng nhập phải lớn hơn 0")
        @Max(value = 10000, message = "Số lượng nhập mỗi dòng tối đa là 10.000")
        private int quantity;

        @NotNull(message = "Giá vốn đơn vị không được để trống")
        @Digits(integer = 9, fraction = 0, message = "Giá vốn đơn vị phải là số nguyên VNĐ")
        @DecimalMin(value = "1000", message = "Giá vốn đơn vị tối thiểu là 1.000đ")
        @DecimalMax(value = "100000000", message = "Giá vốn đơn vị không vượt quá 100.000.000đ")
        private BigDecimal unitCost;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateStockImportRequest {
        @NotBlank(message = "Tên nhà cung cấp không được để trống")
        @Size(min = 2, max = 100, message = "Tên nhà cung cấp phải từ 2 đến 100 ký tự")
        private String supplierName;

        @Size(max = 300, message = "Ghi chú không vượt quá 300 ký tự")
        private String note;

        @NotEmpty(message = "Phiếu nhập kho phải có ít nhất 1 mặt hàng")
        @Valid
        private List<StockImportItemRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockImportItemDto {
        private Long id;
        private Long variantId;
        private String sku;
        private String productName;
        private String colorName;
        private String sizeName;
        private int quantity;
        private BigDecimal unitCost;
        private BigDecimal subtotal;
        private int currentStock;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockImportResponseDto {
        private Long id;
        private String importCode;
        private String supplierName;
        private String note;
        private BigDecimal totalCost;
        private String formattedTotalCost;
        private String createdByEmail;
        private String createdAt;
        private int totalQuantity;
        private int itemCount;
        private List<StockImportItemDto> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerAddressItemDto {
        private Long id;
        private String recipientName;
        @JsonProperty("isDefault")
        private boolean isDefault;
        private String address;
        private String phone;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerOrderHistoryDto {
        private String id;
        private String date;
        private String status;
        private String total;
        private int items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerDto {
        private String id;
        private Long numericId;
        private String name;
        private String email;
        private String phone;
        private String gender;
        private String dateOfBirth;
        private int orders;
        private int totalOrders;
        private String totalSpent;
        private BigDecimal totalSpentRaw;
        private String tier;
        private String accountStatus;
        private String joinedDate;
        private List<CustomerAddressItemDto> addresses;
        private List<CustomerOrderHistoryDto> orderHistory;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReplyTextRequest {
        @NotBlank(message = "Nội dung phản hồi không được để trống")
        @Size(min = 2, max = 500, message = "Nội dung phản hồi phải từ 2 đến 500 ký tự")
        private String reply;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateCustomerStatusRequest {
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardStatsDto {
        private BigDecimal totalRevenue;
        private BigDecimal totalProfit;
        private BigDecimal totalImportCost;
        private double revenueChange;
        private long newCustomers;
        private double customerChange;
        private long totalOrders;
        private double orderChange;
        private long onlineSales;
        private long onlineSalesChange;
        private long pendingOrders;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentOrderSummaryDto {
        private String id;
        private String orderCode;
        private String customerName;
        private String date;
        private BigDecimal amount;
        private String status; // pending, completed, shipping, cancelled
        private String avatarFallback;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChartPointDto {
        private String name;
        private BigDecimal total;
        private BigDecimal profit;
        private long orders;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryShareDto {
        private String name;
        private BigDecimal value;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponseDto {
        private DashboardStatsDto stats;
        private List<RecentOrderSummaryDto> recentOrders;
        private List<ChartPointDto> chartData;
        private List<CategoryShareDto> categorySales;
        private List<CatalogDtos.VariantDto> lowStockVariants;
    }
}
