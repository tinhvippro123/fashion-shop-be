package com.fashionshop.be.dto;

import com.fashionshop.be.domain.enums.BannerPosition;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

public class BannerDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BannerResponseDto {
        private Long id;
        private String title;
        private String subtitle;
        private String imageUrl;
        private String targetUrl;
        private BannerPosition position;
        private Integer sortOrder;
        @JsonProperty("isActive")
        private boolean isActive;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateBannerRequest {
        @NotBlank(message = "Tiêu đề banner không được để trống")
        @Size(min = 2, max = 100, message = "Tiêu đề banner phải từ 2 đến 100 ký tự")
        private String title;

        @Size(max = 150, message = "Phụ đề banner không vượt quá 150 ký tự")
        private String subtitle;

        @NotBlank(message = "Đường dẫn ảnh không được để trống")
        @Size(max = 500, message = "Đường dẫn ảnh không vượt quá 500 ký tự")
        @Pattern(regexp = "^(/(?!/)[^\\s]*|https?://[^\\s]+)$", message = "Đường dẫn ảnh phải bắt đầu bằng / hoặc http(s)://")
        private String imageUrl;

        @Size(max = 300, message = "Đường dẫn đích không vượt quá 300 ký tự")
        @Pattern(regexp = "^$|^(/(?!/)[^\\s]*|https?://[^\\s]+)$", message = "Đường dẫn đích phải bắt đầu bằng / hoặc http(s)://")
        private String targetUrl;

        @NotNull(message = "Vị trí banner không được để trống")
        private BannerPosition position;

        @Min(value = 0, message = "Thứ tự hiển thị không được âm")
        @Max(value = 99, message = "Thứ tự hiển thị tối đa là 99")
        private Integer sortOrder;

        private Boolean isActive;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateBannerRequest {
        @Size(min = 2, max = 100, message = "Tiêu đề banner phải từ 2 đến 100 ký tự")
        private String title;
        @Size(max = 150, message = "Phụ đề banner không vượt quá 150 ký tự")
        private String subtitle;
        @Size(max = 500, message = "Đường dẫn ảnh không vượt quá 500 ký tự")
        @Pattern(regexp = "^$|^(/(?!/)[^\\s]*|https?://[^\\s]+)$", message = "Đường dẫn ảnh phải bắt đầu bằng / hoặc http(s)://")
        private String imageUrl;
        @Size(max = 300, message = "Đường dẫn đích không vượt quá 300 ký tự")
        @Pattern(regexp = "^$|^(/(?!/)[^\\s]*|https?://[^\\s]+)$", message = "Đường dẫn đích phải bắt đầu bằng / hoặc http(s)://")
        private String targetUrl;
        private BannerPosition position;
        @Min(value = 0, message = "Thứ tự hiển thị không được âm")
        @Max(value = 99, message = "Thứ tự hiển thị tối đa là 99")
        private Integer sortOrder;
        private Boolean isActive;
    }
}

