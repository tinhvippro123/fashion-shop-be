package com.fashionshop.be.dto;

import com.fashionshop.be.domain.enums.ContactStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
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
        @Size(max = 150, message = "Họ tên không vượt quá 150 ký tự")
        private String fullName;

        @NotBlank(message = "Vui lòng nhập địa chỉ email")
        @Email(message = "Địa chỉ email không đúng định dạng")
        @Size(max = 150, message = "Email không vượt quá 150 ký tự")
        private String email;

        @Size(max = 30, message = "Số điện thoại không vượt quá 30 ký tự")
        private String phone;

        @NotBlank(message = "Vui lòng chọn hoặc nhập chủ đề liên hệ")
        @Size(max = 200, message = "Chủ đề không vượt quá 200 ký tự")
        private String subject;

        @NotBlank(message = "Vui lòng nhập nội dung cần hỗ trợ")
        @Size(max = 3000, message = "Nội dung không vượt quá 3000 ký tự")
        private String message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReplyContactRequest {
        @NotBlank(message = "Vui lòng nhập nội dung phản hồi")
        @Size(max = 3000, message = "Nội dung phản hồi không vượt quá 3000 ký tự")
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
