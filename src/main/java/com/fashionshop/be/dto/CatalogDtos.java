package com.fashionshop.be.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class CatalogDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategorySimpleDto {
        private Long id;
        private String name;
        private String slug;
        private CategorySimpleDto parent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryDto {
        private String id;
        private Long numericId;
        private Long parentId;
        private String parentName;
        private String name;
        private String slug;
        private String description;
        private long productCount;
        private String status;
        @JsonProperty("isActive")
        private boolean isActive;
        private List<CategoryDto> children;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryUpsertRequest {
        @NotBlank(message = "Tên danh mục không được để trống")
        @Size(min = 2, max = 50, message = "Tên danh mục phải từ 2 đến 50 ký tự")
        private String name;
        @Size(max = 60, message = "Đường dẫn (slug) không vượt quá 60 ký tự")
        @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug chỉ gồm chữ thường không dấu, số và dấu gạch ngang")
        private String slug;
        @Size(max = 200, message = "Mô tả danh mục không vượt quá 200 ký tự")
        private String description;
        private Long parentId;
        private Boolean isActive;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ColorDto {
        private Long id;
        @NotBlank(message = "Tên màu sắc không được để trống")
        @Size(min = 2, max = 30, message = "Tên màu sắc phải từ 2 đến 30 ký tự")
        @Pattern(regexp = "^(?=.*\\p{L})[\\p{L}\\p{M}0-9\\s/-]+$", message = "Tên màu sắc phải chứa chữ cái và không gồm ký tự đặc biệt")
        private String name;
        @Size(max = 7, message = "Mã màu Hex không vượt quá 7 ký tự")
        @Pattern(regexp = "^$|^#([0-9A-Fa-f]{3}|[0-9A-Fa-f]{6})$", message = "Mã màu Hex không hợp lệ (VD: #111111)")
        private String hexCode;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SizeDto {
        private Long id;
        @NotBlank(message = "Tên kích thước không được để trống")
        @Size(min = 1, max = 10, message = "Tên kích thước phải từ 1 đến 10 ký tự")
        @Pattern(regexp = "^[A-Za-z0-9/_-]+(?:\\s[A-Za-z0-9/_-]+)*$", message = "Tên kích thước chỉ chứa chữ cái không dấu, số, khoảng trắng đơn hoặc dấu gạch")
        private String name;
        @Min(value = 0, message = "Thứ tự sắp xếp không được âm")
        @Max(value = 99, message = "Thứ tự sắp xếp tối đa là 99")
        private int sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductImageDto {
        private Long id;
        private String imageUrl;
        private int displayOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VariantDto {
        private Long id;
        private String sku;
        private BigDecimal price;
        private BigDecimal costPrice;
        private int stock;
        private SizeDto size;
        private String colorName;
        private String hexCode;
        private Long productId;
        private String productName;
        private String imageUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductColorDto {
        private Long id;
        @JsonProperty("isActive")
        private boolean isActive;
        private ColorDto color;
        private List<ProductImageDto> images;
        private List<VariantDto> variants;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminOptionDto {
        private String name;
        private List<String> values;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminVariantPayloadDto {
        private Long id;
        @Size(max = 35, message = "Mã SKU không vượt quá 35 ký tự")
        @Pattern(regexp = "^$|^[A-Za-z0-9_-]+$", message = "Mã SKU chỉ chứa chữ không dấu, số, dấu gạch ngang hoặc gạch dưới")
        private String sku;
        @Digits(integer = 9, fraction = 0, message = "Giá biến thể phải là số nguyên VNĐ")
        @DecimalMin(value = "0", message = "Giá biến thể không được âm")
        @DecimalMax(value = "100000000", message = "Giá biến thể không vượt quá 100.000.000đ")
        private BigDecimal price;
        @Digits(integer = 9, fraction = 0, message = "Giá vốn phải là số nguyên VNĐ")
        @DecimalMin(value = "0", message = "Giá vốn không được âm")
        @DecimalMax(value = "100000000", message = "Giá vốn không vượt quá 100.000.000đ")
        private BigDecimal costPrice;
        @Min(value = 0, message = "Tồn kho biến thể không được âm")
        @Max(value = 10000, message = "Tồn kho biến thể tối đa là 10.000")
        private int stock;
        private Map<String, String> options;
        private String image;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductResponseDto {
        private Long id;
        private String name;
        private String slug;
        private String sku;
        private String brand;
        private BigDecimal basePrice;
        private BigDecimal effectivePrice;
        private String formattedPrice;
        private int discountPercent;
        private String description;
        private String material;
        private String careInstructions;
        @JsonProperty("isNew")
        private boolean isNew;
        @JsonProperty("isBestSeller")
        private boolean isBestSeller;
        @JsonProperty("isActive")
        private boolean isActive;
        private int totalStock;
        private int sold;
        private double rating;
        private long reviewCount;
        private CategorySimpleDto category;
        private List<ProductColorDto> productColors;
        private List<String> images;
        private Map<String, List<String>> colorImages;
        private List<AdminOptionDto> options;
        private List<AdminVariantPayloadDto> adminVariants;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminProductUpsertRequest {
        @NotBlank(message = "Tên sản phẩm không được để trống")
        @Size(min = 3, max = 80, message = "Tên sản phẩm phải từ 3 đến 80 ký tự")
        private String name;
        @Size(max = 5000, message = "Mô tả sản phẩm không vượt quá 5000 ký tự")
        private String description;
        @Size(max = 100, message = "Chất liệu không vượt quá 100 ký tự")
        private String material;
        @Size(max = 5000, message = "Hướng dẫn bảo quản không vượt quá 5000 ký tự")
        private String careInstructions;
        @Digits(integer = 9, fraction = 0, message = "Giá bán phải là số nguyên VNĐ")
        @DecimalMin(value = "0", message = "Giá bán không được âm")
        @DecimalMax(value = "100000000", message = "Giá bán không vượt quá 100.000.000đ")
        private BigDecimal price;
        @Min(value = 0, message = "% giảm giá không được âm")
        @Max(value = 90, message = "% giảm giá tối đa là 90%")
        private Integer discountPercent;
        private Boolean isNew;
        private Boolean isBestSeller;
        @Size(max = 20, message = "Mã SKU gốc không vượt quá 20 ký tự")
        @Pattern(regexp = "^$|^[A-Za-z0-9_-]+$", message = "Mã SKU gốc chỉ chứa chữ không dấu, số, dấu gạch ngang hoặc gạch dưới")
        private String sku;
        @Min(value = 0, message = "Số lượng tồn kho không được âm")
        @Max(value = 10000, message = "Số lượng tồn kho tối đa là 10.000")
        private Integer stock;
        @NotBlank(message = "Danh mục không được để trống")
        private String category;
        @Size(max = 30, message = "Nhãn hiệu không vượt quá 30 ký tự")
        private String brand;
        private List<String> images;
        private Map<String, List<String>> colorImages;
        private List<AdminOptionDto> options;
        @Valid
        private List<AdminVariantPayloadDto> variants;
        private String status;

        public AdminProductUpsertRequest(
                String name,
                String description,
                BigDecimal price,
                Integer discountPercent,
                Boolean isNew,
                Boolean isBestSeller,
                String sku,
                Integer stock,
                String category,
                String brand,
                List<String> images,
                List<AdminOptionDto> options,
                List<AdminVariantPayloadDto> variants,
                String status) {
            this.name = name;
            this.description = description;
            this.price = price;
            this.discountPercent = discountPercent;
            this.isNew = isNew;
            this.isBestSeller = isBestSeller;
            this.sku = sku;
            this.stock = stock;
            this.category = category;
            this.brand = brand;
            this.images = images;
            this.options = options;
            this.variants = variants;
            this.status = status;
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionSuggestionsDto {
        private List<String> names;
        private Map<String, List<String>> values;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReviewDto {
        private String id;
        private Long numericId;
        private String productId;
        private String productName;
        private String customerName;
        private String customerPhone;
        private int rating;
        private String comment;
        private String reply;
        @JsonProperty("isHidden")
        private boolean isHidden;
        private String createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateReviewRequest {
        @Min(value = 1, message = "Số sao tối thiểu là 1")
        @Max(value = 5, message = "Số sao tối đa là 5")
        private int rating;

        @NotBlank(message = "Nội dung đánh giá không được để trống")
        @Size(min = 5, max = 500, message = "Nội dung đánh giá phải từ 5 đến 500 ký tự")
        private String comment;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReviewEligibilityDto {
        private boolean canReview;
        private boolean purchased;
        private boolean reviewed;
        private String reason; // "NOT_LOGGED_IN", "NOT_PURCHASED", "ALREADY_REVIEWED", null
    }
}
