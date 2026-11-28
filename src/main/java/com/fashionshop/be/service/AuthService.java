package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.UserAddress;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.dto.AuthDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.exception.UnauthorizedException;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.security.GoogleTokenVerifier;
import com.fashionshop.be.security.GoogleUserProfile;
import com.fashionshop.be.security.JwtTokenProvider;
import com.fashionshop.be.security.OtpPurpose;
import com.fashionshop.be.security.OtpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/**
 * Application Authentication Coordinator (SRP & DIP):
 * Coordinates registration, login, password reset, and Google sign-in while
 * delegating
 * OTP lifecycle to OtpService, Google token parsing to GoogleTokenVerifier, and
 * address-book
 * invariants to the User Aggregate Root.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

        private final UserRepository userRepository;
        private final PasswordEncoder passwordEncoder;
        private final AuthenticationManager authenticationManager;
        private final JwtTokenProvider jwtTokenProvider;
        private final OtpService otpService;
        private final GoogleTokenVerifier googleTokenVerifier;
        private final EmailSender emailSender;
        private final UserMapper userMapper;

        // ================= REGISTER & REGISTER OTP =================

        @Transactional(readOnly = true)
        public AuthDtos.SendOtpResponse sendRegisterOtp(AuthDtos.SendOtpRequest request) {
                String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
                if (userRepository.existsByEmailIgnoreCase(email)) {
                        throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
                }

                String code = otpService.issueOtp(OtpPurpose.REGISTER, email);

                boolean sentRealEmail = emailSender.sendOtpEmail(
                                email,
                                code,
                                "Đăng Ký Tài Khoản",
                                "Bạn đang thực hiện đăng ký tài khoản mới tại LUXE Fashion");

                return AuthDtos.SendOtpResponse.builder()
                                .email(email)
                                .expiresInSeconds(otpService.getExpirySeconds())
                                .sentViaSmtp(sentRealEmail)
                                .otpCode(null)
                                .build();
        }

        @Transactional
        public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
                String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
                if (userRepository.existsByEmailIgnoreCase(email)) {
                        throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
                }

                otpService.verifyAndConsumeOtp(OtpPurpose.REGISTER, email, request.getOtpCode());

                User user = User.builder()
                                .email(email)
                                .fullName(request.getFullName().trim())
                                .phone(request.getPhone() == null ? "" : request.getPhone().trim())
                                .gender(request.getGender())
                                .dateOfBirth(request.getDateOfBirth())
                                .passwordHash(passwordEncoder.encode(request.getPassword()))
                                .role(Role.CUSTOMER)
                                .status(UserStatus.ACTIVE)
                                .build();

                // GRASP Creator & Aggregate Root: attach initial default address through
                // User.addAddress(...)
                if (request.getProvince() != null && !request.getProvince().isBlank()) {
                        String fullAddr = UserAddress.composeFullAddress(
                                        request.getStreetAddress(),
                                        request.getWard(),
                                        request.getDistrict(),
                                        request.getProvince(),
                                        null);

                        UserAddress address = UserAddress.builder()
                                        .user(user)
                                        .recipientName(user.getFullName())
                                        .phone(user.getPhone() != null && !user.getPhone().isBlank() ? user.getPhone()
                                                        : "0900000000")
                                        .province(request.getProvince().trim())
                                        .district(request.getDistrict() != null ? request.getDistrict().trim() : "")
                                        .ward(request.getWard() != null ? request.getWard().trim() : "")
                                        .streetAddress(request.getStreetAddress() != null
                                                        ? request.getStreetAddress().trim()
                                                        : "")
                                        .fullAddress(fullAddr)
                                        .isDefault(true)
                                        .build();
                        user.addAddress(address);
                }

                User saved = userRepository.save(user);
                String token = jwtTokenProvider.generateToken(saved);
                return AuthDtos.AuthResponse.builder()
                                .token(token)
                                .user(userMapper.toUserDto(saved))
                                .build();
        }

        // ================= FORGOT PASSWORD =================

        @Transactional(readOnly = true)
        public AuthDtos.SendOtpResponse sendForgotPasswordOtp(AuthDtos.ForgotPasswordSendOtpRequest request) {
                String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
                User user = userRepository.findByEmailIgnoreCase(email)
                                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND));

                user.ensureActiveAccount();

                String code = otpService.issueOtp(OtpPurpose.FORGOT_PASSWORD, email);

                boolean sentRealEmail = emailSender.sendOtpEmail(
                                email,
                                code,
                                "Khôi Phục Mật Khẩu",
                                "Hệ thống nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn");

                return AuthDtos.SendOtpResponse.builder()
                                .email(email)
                                .expiresInSeconds(otpService.getExpirySeconds())
                                .sentViaSmtp(sentRealEmail)
                                .otpCode(null)
                                .build();
        }

        @Transactional
        public void resetPassword(AuthDtos.ForgotPasswordResetRequest request) {
                String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
                User user = userRepository.findByEmailIgnoreCase(email)
                                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND));

                otpService.verifyAndConsumeOtp(OtpPurpose.FORGOT_PASSWORD, email, request.getOtpCode());

                user.changePasswordHash(passwordEncoder.encode(request.getNewPassword()));
                userRepository.save(user);
                log.info("[LUXE AUTH] Đã cập nhật mật khẩu mới thành công cho email: {}", email);
        }

        // ================= GOOGLE LOGIN =================

        @Transactional
        public AuthDtos.AuthResponse loginWithGoogle(AuthDtos.GoogleLoginRequest request) {
                GoogleUserProfile profile = googleTokenVerifier.verifyAndExtractProfile(
                                request == null ? null : request.getCredential());

                User user = userRepository.findByEmailIgnoreCase(profile.email()).orElse(null);

                if (user != null) {
                        user.ensureActiveAccount();
                        if (user.attachAvatarIfAbsent(profile.avatarUrl())) {
                                userRepository.save(user);
                        }
                } else {
                        user = User.builder()
                                        .email(profile.email())
                                        .fullName(profile.fullName())
                                        .avatarUrl(profile.avatarUrl())
                                        .gender("FEMALE")
                                        .phone("")
                                        .passwordHash(passwordEncoder.encode(UUID.randomUUID().toString()))
                                        .role(Role.CUSTOMER)
                                        .status(UserStatus.ACTIVE)
                                        .build();
                        user = userRepository.save(user);
                        log.info("[LUXE GOOGLE LOGIN] Đã tự động tạo tài khoản mới cho Google User: {}",
                                        profile.email());
                }

                String token = jwtTokenProvider.generateToken(user);
                return AuthDtos.AuthResponse.builder()
                                .token(token)
                                .user(userMapper.toUserDto(user))
                                .build();
        }

        // ================= STANDARD LOGIN =================

        @Transactional(readOnly = true)
        public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
                String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
                User user = userRepository.findByEmailIgnoreCase(email)
                                .orElseThrow(() -> new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS));

                user.ensureActiveAccount();

                authenticationManager.authenticate(
                                new UsernamePasswordAuthenticationToken(email, request.getPassword()));

                String token = jwtTokenProvider.generateToken(user);
                return AuthDtos.AuthResponse.builder()
                                .token(token)
                                .user(userMapper.toUserDto(user))
                                .build();
        }

        public static void validateBirthDate(LocalDate dob) {
                User.validateBirthDate(dob);
        }

        public static String normalizeGender(String raw) {
                return User.normalizeGender(raw);
        }
}
