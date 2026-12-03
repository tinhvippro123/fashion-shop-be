package com.fashionshop.be.dto;

import com.fashionshop.be.domain.enums.ContactStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

public class ContactDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateContactRequest {
        @NotBlank(message = "Vui lòng nhập họ và tên")
        @Size(min = 2, max = 50, message = "Họ và tên phải từ 2 đến 50 ký tự")
        @Pattern(regexp = "^(?=.*\\p{L})[\\p{L}\\p{M}\\s'.-]+$", message = "Họ và tên chỉ được chứa chữ cái và khoảng trắng")
        private String fullName;

        @NotBlank(message = "Vui lòng nhập địa chỉ email")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Địa chỉ email không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String email;

        @Pattern(regexp = "^$|^0[35789]\\d{8}$", message = "Số điện thoại phải gồm đúng 10 chữ số (đầu số 03, 05, 07, 08 hoặc 09)")
        private String phone;

        @NotBlank(message = "Vui lòng chọn hoặc nhập chủ đề liên hệ")
        @Size(min = 3, max = 100, message = "Chủ đề phải từ 3 đến 100 ký tự")
        private String subject;

        @NotBlank(message = "Vui lòng nhập nội dung cần hỗ trợ")
        @Size(min = 10, max = 1000, message = "Nội dung liên hệ phải từ 10 đến 1000 ký tự")
        private String message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReplyContactRequest {
        @NotBlank(message = "Vui lòng nhập nội dung phản hồi")
        @Size(min = 2, max = 1000, message = "Nội dung phản hồi phải từ 2 đến 1000 ký tự")
        private String reply;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContactResponseDto {
        private Long id;
        private String fullName;
        private String email;
        private String phone;
        private String subject;
        private String message;
        private ContactStatus status;
        private String adminReply;
        private LocalDateTime repliedAt;
        private LocalDateTime createdAt;
    }
}
