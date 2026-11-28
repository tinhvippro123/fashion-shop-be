package com.fashionshop.be.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

public class AuthDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginRequest {
        @NotBlank(message = "Email không được để trống")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String email;

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(max = 64, message = "Mật khẩu không vượt quá 64 ký tự")
        private String password;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SendOtpRequest {
        @NotBlank(message = "Email không được để trống")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String email;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SendOtpResponse {
        private String email;
        private int expiresInSeconds;
        private boolean sentViaSmtp;
        private String otpCode;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterRequest {
        @NotBlank(message = "Họ và tên không được để trống")
        @Size(min = 2, max = 50, message = "Họ và tên phải từ 2 đến 50 ký tự")
        @Pattern(regexp = "^(?=.*\\p{L})[\\p{L}\\p{M}\\s'.-]+$", message = "Họ và tên chỉ được chứa chữ cái và khoảng trắng")
        private String fullName;

        @NotBlank(message = "Email không được để trống")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String email;

        @NotBlank(message = "Số điện thoại không được để trống")
        @Pattern(regexp = "^0[35789]\\d{8}$", message = "Số điện thoại phải gồm đúng 10 chữ số (đầu số 03, 05, 07, 08 hoặc 09)")
        private String phone;

        private String gender;

        @NotNull(message = "Vui lòng chọn ngày sinh")
        @Past(message = "Ngày sinh phải là ngày trong quá khứ")
        private LocalDate dateOfBirth;

        @NotBlank(message = "Vui lòng nhập mã OTP xác thực email")
        @Pattern(regexp = "^\\d{6}$", message = "Mã OTP phải gồm đúng 6 chữ số")
        private String otpCode;

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 6, max = 32, message = "Mật khẩu phải từ 6 đến 32 ký tự")
        @Pattern(regexp = "^\\S+$", message = "Mật khẩu không được chứa khoảng trắng")
        private String password;

        @Size(max = 60, message = "Tỉnh/Thành phố không vượt quá 60 ký tự")
        private String province;
        @Size(max = 60, message = "Quận/Huyện không vượt quá 60 ký tự")
        private String district;
        @Size(max = 60, message = "Phường/Xã không vượt quá 60 ký tự")
        private String ward;
        @Size(max = 150, message = "Địa chỉ cụ thể không vượt quá 150 ký tự")
        private String streetAddress;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserDto {
        private String id;
        private String name;
        private String fullName;
        private String email;
        private String phone;
        private String gender;
        private String dateOfBirth;
        private String avatar;
        private String role;
        @JsonProperty("isAdmin")
        private boolean isAdmin;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AuthResponse {
        private String token;
        private UserDto user;

        public AuthResponse withoutToken() {
            return AuthResponse.builder()
                    .user(this.user)
                    .build();
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateProfileRequest {
        @NotBlank(message = "Họ và tên không được để trống")
        @Size(min = 2, max = 50, message = "Họ và tên phải từ 2 đến 50 ký tự")
        @Pattern(regexp = "^(?=.*\\p{L})[\\p{L}\\p{M}\\s'.-]+$", message = "Họ và tên chỉ được chứa chữ cái và khoảng trắng")
        private String fullName;

        @Pattern(regexp = "^$|^0[35789]\\d{8}$", message = "Số điện thoại phải gồm đúng 10 chữ số (đầu số 03, 05, 07, 08 hoặc 09)")
        private String phone;
        private String gender;
        @Past(message = "Ngày sinh phải là ngày trong quá khứ")
        private LocalDate dateOfBirth;
        @Size(max = 500, message = "Đường dẫn ảnh đại diện không vượt quá 500 ký tự")
        @Pattern(regexp = "^$|^(/(?!/)[^\\s]*|https?://[^\\s]+)$", message = "Đường dẫn ảnh đại diện không hợp lệ")
        private String avatarUrl;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChangePasswordRequest {
        @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại")
        @Size(max = 64, message = "Mật khẩu không vượt quá 64 ký tự")
        private String currentPassword;

        @NotBlank(message = "Vui lòng nhập mật khẩu mới")
        @Size(min = 6, max = 32, message = "Mật khẩu mới phải từ 6 đến 32 ký tự")
        @Pattern(regexp = "^\\S+$", message = "Mật khẩu mới không được chứa khoảng trắng")
        private String newPassword;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressDto {
        private Long id;
        private String recipientName;
        private String phone;
        private String province;
        private String district;
        private String ward;
        private String streetAddress;
        private String fullAddress;
        @JsonProperty("isDefault")
        private boolean isDefault;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressUpsertRequest {
        @NotBlank(message = "Tên người nhận không được để trống")
        @Size(min = 2, max = 50, message = "Tên người nhận phải từ 2 đến 50 ký tự")
        @Pattern(regexp = "^(?=.*\\p{L})[\\p{L}\\p{M}\\s'.-]+$", message = "Tên người nhận chỉ được chứa chữ cái và khoảng trắng")
        private String recipientName;

        @NotBlank(message = "Số điện thoại không được để trống")
        @Pattern(regexp = "^0[35789]\\d{8}$", message = "Số điện thoại phải gồm đúng 10 chữ số (đầu số 03, 05, 07, 08 hoặc 09)")
        private String phone;

        @NotBlank(message = "Vui lòng chọn Tỉnh/Thành phố")
        @Size(max = 60, message = "Tỉnh/Thành phố không vượt quá 60 ký tự")
        private String province;
        @NotBlank(message = "Vui lòng chọn Quận/Huyện")
        @Size(max = 60, message = "Quận/Huyện không vượt quá 60 ký tự")
        private String district;
        @NotBlank(message = "Vui lòng chọn Phường/Xã")
        @Size(max = 60, message = "Phường/Xã không vượt quá 60 ký tự")
        private String ward;
        @NotBlank(message = "Vui lòng nhập địa chỉ cụ thể (số nhà, tên đường)")
        @Size(min = 3, max = 150, message = "Địa chỉ cụ thể phải từ 3 đến 150 ký tự")
        private String streetAddress;
        @Size(max = 250, message = "Địa chỉ không vượt quá 250 ký tự")
        private String fullAddress;
        @JsonProperty("isDefault")
        private boolean isDefault;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForgotPasswordSendOtpRequest {
        @NotBlank(message = "Email không được để trống")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String email;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForgotPasswordResetRequest {
        @NotBlank(message = "Email không được để trống")
        @Email(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email không vượt quá 100 ký tự")
        private String email;

        @NotBlank(message = "Vui lòng nhập mã OTP xác thực")
        @Pattern(regexp = "^\\d{6}$", message = "Mã OTP phải gồm đúng 6 chữ số")
        private String otpCode;

        @NotBlank(message = "Mật khẩu mới không được để trống")
        @Size(min = 6, max = 32, message = "Mật khẩu mới phải từ 6 đến 32 ký tự")
        @Pattern(regexp = "^\\S+$", message = "Mật khẩu mới không được chứa khoảng trắng")
        private String newPassword;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GoogleLoginRequest {
        @NotBlank(message = "Google Credential không được để trống")
        private String credential;
    }
}
