package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.UserAddress;
import com.fashionshop.be.domain.entity.Wishlist;
import com.fashionshop.be.dto.AuthDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.UserAddressRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.repository.WishlistRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final SecurityUtils securityUtils;
    private final UserRepository userRepository;
    private final UserAddressRepository userAddressRepository;
    private final OrderRepository orderRepository;
    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final CatalogService catalogService;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public AuthDtos.UserDto getProfile() {
        User user = securityUtils.getCurrentUserRequired();
        return AuthService.toUserDto(user);
    }

    @Transactional
    public AuthDtos.UserDto updateProfile(AuthDtos.UpdateProfileRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        user.setFullName(request.getFullName().trim());
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone().trim());
        }
        if (request.getGender() != null && !request.getGender().isBlank()) {
            user.setGender(AuthService.normalizeGender(request.getGender()));
        }
        if (request.getDateOfBirth() != null) {
            AuthService.validateBirthDate(request.getDateOfBirth());
            user.setDateOfBirth(request.getDateOfBirth());
        }
        if (request.getAvatarUrl() != null) {
            user.setAvatarUrl(request.getAvatarUrl().trim());
        }
        return AuthService.toUserDto(userRepository.save(user));
    }

    @Transactional
    public void changePassword(AuthDtos.ChangePasswordRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.NEW_PASSWORD_SAME_AS_OLD);
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public List<AuthDtos.AddressDto> getMyAddresses() {
        User user = securityUtils.getCurrentUserRequired();
        List<UserAddress> addresses = userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId());
        if (addresses.isEmpty()) {
            List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            for (Order o : userOrders) {
                if (o.getShippingAddress() != null && !o.getShippingAddress().isBlank()) {
                    String norm = AddressUtils.normalize(o.getShippingAddress());
                    boolean already = addresses.stream().anyMatch(a -> a.getFullAddress() != null && AddressUtils.normalize(a.getFullAddress()).equals(norm));
                    if (!already) {
                        AddressUtils.ParsedAddress parsed = AddressUtils.parseAddress(o.getShippingAddress());
                        String recipientName = o.getRecipientName() != null && !o.getRecipientName().isBlank() ? o.getRecipientName().trim() : user.getFullName();
                        String phone = o.getRecipientPhone() != null && !o.getRecipientPhone().isBlank() ? o.getRecipientPhone().trim() : (user.getPhone() != null ? user.getPhone() : "0900000000");

                        UserAddress newAddr = UserAddress.builder()
                                .user(user)
                                .recipientName(recipientName)
                                .phone(phone)
                                .province(parsed.getProvince())
                                .district(parsed.getDistrict())
                                .ward(parsed.getWard())
                                .streetAddress(parsed.getStreetAddress())
                                .fullAddress(parsed.getFullAddress())
                                .isDefault(addresses.isEmpty())
                                .build();
                        addresses.add(userAddressRepository.save(newAddr));

                        if ((user.getPhone() == null || user.getPhone().isBlank()) && !phone.isBlank()) {
                            user.setPhone(phone);
                            userRepository.save(user);
                        }
                    }
                }
            }
        }
        return addresses.stream()
                .map(this::toAddressDto)
                .toList();
    }

    @Transactional
    public AuthDtos.AddressDto addAddress(AuthDtos.AddressUpsertRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        List<UserAddress> existing = userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId());
        boolean makeDefault = request.isDefault() || existing.isEmpty();
        if (makeDefault) {
            existing.forEach(a -> a.setDefault(false));
            userAddressRepository.saveAll(existing);
        }

        String fullAddr = buildFullAddress(request);
        String phoneInput = request.getPhone() != null ? request.getPhone().trim() : "";

        // Tự động cập nhật số điện thoại cho hồ sơ người dùng nếu tài khoản chưa có số điện thoại
        if ((user.getPhone() == null || user.getPhone().isBlank()) && !phoneInput.isBlank()) {
            user.setPhone(phoneInput);
            userRepository.save(user);
        }

        UserAddress address = UserAddress.builder()
                .user(user)
                .recipientName(request.getRecipientName().trim())
                .phone(phoneInput)
                .province(request.getProvince())
                .district(request.getDistrict())
                .ward(request.getWard())
                .streetAddress(request.getStreetAddress())
                .fullAddress(fullAddr)
                .isDefault(makeDefault)
                .build();

        return toAddressDto(userAddressRepository.save(address));
    }

    @Transactional
    public AuthDtos.AddressDto updateAddress(Long id, AuthDtos.AddressUpsertRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        UserAddress address = userAddressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ADDRESS_NOT_FOUND));

        List<UserAddress> existing = userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId());
        if (request.isDefault() || existing.size() == 1) {
            existing.forEach(a -> a.setDefault(a.getId().equals(id)));
            userAddressRepository.saveAll(existing);
            address.setDefault(true);
        } else if (address.isDefault()) {
            address.setDefault(false);
            existing.stream()
                    .filter(a -> !a.getId().equals(id))
                    .findFirst()
                    .ifPresent(other -> {
                        other.setDefault(true);
                        userAddressRepository.save(other);
                    });
        }

        address.setRecipientName(request.getRecipientName().trim());
        address.setPhone(request.getPhone().trim());
        address.setProvince(request.getProvince());
        address.setDistrict(request.getDistrict());
        address.setWard(request.getWard());
        address.setStreetAddress(request.getStreetAddress());
        address.setFullAddress(buildFullAddress(request));
        return toAddressDto(userAddressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long id) {
        User user = securityUtils.getCurrentUserRequired();
        UserAddress address = userAddressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ADDRESS_NOT_FOUND));
        boolean wasDefault = address.isDefault();
        userAddressRepository.delete(address);
        userAddressRepository.flush();
        if (wasDefault) {
            List<UserAddress> remaining = userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId());
            if (!remaining.isEmpty()) {
                UserAddress nextDefault = remaining.get(0);
                nextDefault.setDefault(true);
                userAddressRepository.save(nextDefault);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> getMyWishlist() {
        User user = securityUtils.getCurrentUserRequired();
        return wishlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(w -> catalogService.toProductDto(w.getProduct(), false))
                .toList();
    }

    @Transactional
    public boolean toggleWishlist(Long productId) {
        User user = securityUtils.getCurrentUserRequired();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));

        return wishlistRepository.findByUserIdAndProductId(user.getId(), productId)
                .map(existing -> {
                    wishlistRepository.delete(existing);
                    return false;
                })
                .orElseGet(() -> {
                    wishlistRepository.save(Wishlist.builder().user(user).product(product).build());
                    return true;
                });
    }

    private String buildFullAddress(AuthDtos.AddressUpsertRequest req) {
        if (req.getFullAddress() != null && !req.getFullAddress().isBlank()) {
            return req.getFullAddress().trim();
        }
        String joined = Stream.of(req.getStreetAddress(), req.getWard(), req.getDistrict(), req.getProvince())
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
        if (joined.isBlank()) {
            throw new BusinessException(ErrorCode.ADDRESS_DETAIL_EMPTY);
        }
        return joined;
    }

    private AuthDtos.AddressDto toAddressDto(UserAddress a) {
        return AuthDtos.AddressDto.builder()
                .id(a.getId())
                .recipientName(a.getRecipientName())
                .phone(a.getPhone())
                .province(a.getProvince())
                .district(a.getDistrict())
                .ward(a.getWard())
                .streetAddress(a.getStreetAddress())
                .fullAddress(a.getFullAddress())
                .isDefault(a.isDefault())
                .build();
    }
}

