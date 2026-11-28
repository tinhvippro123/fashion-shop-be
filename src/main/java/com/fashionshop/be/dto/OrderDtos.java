package com.fashionshop.be.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VoucherDto {
        private String id;
        private Long numericId;
        private String code;
        private String name;
        private String discountType;
        private BigDecimal discountValue;
        private BigDecimal minOrderValueRaw;
        private BigDecimal maxDiscountAmount;
        private LocalDateTime startDate;
        private LocalDateTime endDate;
        private Integer usageLimit;
        private int usedCount;
        private String rawStatus;

        // UI-aligned formatted fields
        private String discountAmount;
        private String minOrderValue;
        private String quantity;
        private String status;
        private String duration;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VoucherUpsertRequest {
        @NotBlank(message = "Mã giảm giá không được để trống")
        @Size(min = 3, max = 20, message = "Mã giảm giá phải từ 3 đến 20 ký tự")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã giảm giá chỉ chứa chữ cái, số, dấu gạch dưới hoặc gạch ngang")
        private String code;
        @Size(max = 80, message = "Tên chương trình không vượt quá 80 ký tự")
        private String name;
        @NotBlank(message = "Loại giảm giá không được để trống")
        private String discountType; // PERCENTAGE or FIXED_AMOUNT
        @NotNull(message = "Giá trị giảm không được để trống")
        @DecimalMin(value = "1", message = "Giá trị giảm phải lớn hơn 0")
        @DecimalMax(value = "50000000", message = "Giá trị giảm tối đa 50.000.000đ")
        private BigDecimal discountValue;
        @DecimalMin(value = "0", message = "Đơn tối thiểu không được âm")
        @DecimalMax(value = "100000000", message = "Đơn tối thiểu không vượt quá 100.000.000đ")
        private BigDecimal minOrderValue;
        @DecimalMin(value = "0", message = "Mức giảm tối đa không được âm")
        @DecimalMax(value = "50000000", message = "Mức giảm tối đa không vượt quá 50.000.000đ")
        private BigDecimal maxDiscountAmount;
        @NotNull(message = "Vui lòng chọn ngày bắt đầu")
        private LocalDateTime startDate;
        @NotNull(message = "Vui lòng chọn ngày kết thúc")
        private LocalDateTime endDate;
        @NotNull(message = "Vui lòng nhập số lượt sử dụng")
        @Min(value = 1, message = "Số lượt sử dụng tối thiểu là 1")
        @Max(value = 100000, message = "Số lượt sử dụng tối đa là 100.000")
        private Integer usageLimit;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidateVoucherRequest {
        @NotBlank(message = "Vui lòng nhập mã giảm giá")
        private String code;
        @NotNull(message = "Tổng tiền đơn hàng không hợp lệ")
        @DecimalMin(value = "0", message = "Tổng tiền đơn hàng không được âm")
        private BigDecimal subtotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidateVoucherResponse {
        private String code;
        private String name;
        private BigDecimal discountAmount;
        private BigDecimal subtotal;
        private BigDecimal finalSubtotal;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateOrderItemRequest {
        @NotNull(message = "Thiếu mã biến thể sản phẩm")
        private Long variantId;

        @Min(value = 1, message = "Số lượng tối thiểu là 1")
        @Max(value = 50, message = "Số lượng tối đa cho mỗi sản phẩm là 50")
        private int quantity;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateOrderRequest {
        @NotBlank(message = "Họ tên người nhận không được để trống")
        @Size(min = 2, max = 40, message = "Họ tên người nhận phải từ 2 đến 40 ký tự")
        @Pattern(regexp = "^[\\p{L}\\s]+$", message = "Họ tên người nhận chỉ được chứa chữ cái và khoảng trắng")
        private String recipientName;

        @NotBlank(message = "Số điện thoại người nhận không được để trống")
        @Pattern(regexp = "^0[35789]\\d{8}$", message = "Số điện thoại người nhận phải gồm đúng 10 chữ số (đầu số 03, 05, 07, 08 hoặc 09)")
        private String recipientPhone;

        @Email(regexp = "^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email người nhận không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String recipientEmail;

        @NotBlank(message = "Địa chỉ giao hàng không được để trống")
        @Size(min = 10, max = 250, message = "Địa chỉ giao hàng phải từ 10 đến 250 ký tự")
        private String shippingAddress;

        private String paymentMethod; // COD, VNPAY
        @Size(max = 20, message = "Mã giảm giá không vượt quá 20 ký tự")
        private String voucherCode;
        @Size(max = 300, message = "Ghi chú không vượt quá 300 ký tự")
        private String note;

        @NotEmpty(message = "Giỏ hàng không được trống")
        @Valid
        private List<CreateOrderItemRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemDto {
        private String id;
        private Long variantId;
        private Long productId;
        private String productSlug;
        private String name;
        private String image;
        private String variantInfo;
        private String colorName;
        private String sizeName;
        private String sku;
        private BigDecimal price;
        private BigDecimal costPrice;
        private int quantity;
        private BigDecimal totalPrice;

        @JsonProperty("isReviewed")
        private boolean isReviewed;

        @JsonProperty("reviewed")
        public boolean isReviewedField() {
            return isReviewed;
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerInfoDto {
        private String id;
        private String name;
        private String type;
        private String email;
        private String phone;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShippingInfoDto {
        private String address;
        private String method;
        private String code;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AppliedPromotionDto {
        private String id;
        private String name;
        private String code;
        private BigDecimal discountAmount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderResponseDto {
        private String id;
        private Long numericId;
        private String orderCode;
        private String customerName;
        private String customerEmail;
        private String customerPhone;
        private String date;
        private String createdAt;
        private String updatedAt;
        private String confirmedAt;
        private String shippingAt;
        private String completedAt;
        private String cancelledAt;
        private String status;
        private String paymentStatus;
        private String paymentMethod;
        private String payment;
        private String paymentUrl;
        private String total;
        private BigDecimal subtotal;
        private BigDecimal shippingFee;
        private BigDecimal discount;
        private BigDecimal totalAmount;
        private String voucherCode;
        private String note;
        private String cancelReason;
        private List<OrderItemDto> items;
        private List<AppliedPromotionDto> appliedPromotions;
        private CustomerInfoDto customer;
        private ShippingInfoDto shipping;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateOrderStatusRequest {
        @NotBlank(message = "Trạng thái mới không được để trống")
        private String status;
        @Size(max = 300, message = "Lý do không vượt quá 300 ký tự")
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CancelOrderRequest {
        @Size(max = 300, message = "Lý do hủy không vượt quá 300 ký tự")
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DirectPayRequest {
        private String orderCode;
        private String bankCode;
        private String phone;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VoucherActionRequest {
        private String action;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VnPayCallbackResult {
        private boolean success;
        private String orderCode;
        private Long orderId;
        private BigDecimal amount;
        private String bankCode;
        private String transactionNo;
        private String responseCode;
        private String message;
        private String payDate;
    }
}

