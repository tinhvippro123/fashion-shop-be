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
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.repository.WishlistRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final SecurityUtils securityUtils;
    private final UserRepository userRepository;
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
        user.updateProfile(
                request.getFullName(),
                request.getPhone(),
                request.getGender(),
                request.getDateOfBirth(),
                request.getAvatarUrl()
        );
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
        user.changePasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public List<AuthDtos.AddressDto> getMyAddresses() {
        User user = securityUtils.getCurrentUserRequired();
        if (user.getAddresses().isEmpty()) {
            List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            boolean mutated = false;
            for (Order o : userOrders) {
                if (AddressUtils.syncShippingAddressToUser(user, o.getRecipientName(), o.getRecipientPhone(), o.getShippingAddress())) {
                    mutated = true;
                }
            }
            if (mutated) {
                user = userRepository.saveAndFlush(user);
            }
        }
        return user.getAddressesSorted().stream()
                .map(this::toAddressDto)
                .toList();
    }

    @Transactional
    public AuthDtos.AddressDto addAddress(AuthDtos.AddressUpsertRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        String fullAddr = UserAddress.composeFullAddress(
                request.getStreetAddress(),
                request.getWard(),
                request.getDistrict(),
                request.getProvince(),
                request.getFullAddress()
        );
        String phoneInput = request.getPhone() != null ? request.getPhone().trim() : "";
        user.fillPhoneIfAbsent(phoneInput);

        UserAddress address = UserAddress.builder()
                .user(user)
                .recipientName(request.getRecipientName().trim())
                .phone(phoneInput)
                .province(request.getProvince())
                .district(request.getDistrict())
                .ward(request.getWard())
                .streetAddress(request.getStreetAddress())
                .fullAddress(fullAddr)
                .isDefault(request.isDefault())
                .build();

        user.addAddress(address);
        User savedUser = userRepository.saveAndFlush(user);
        UserAddress persisted = savedUser.getAddresses().stream()
                .filter(a -> a.getId() != null)
                .max(Comparator.comparingLong(UserAddress::getId))
                .orElse(address);
        return toAddressDto(persisted);
    }

    @Transactional
    public AuthDtos.AddressDto updateAddress(Long id, AuthDtos.AddressUpsertRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        String fullAddr = UserAddress.composeFullAddress(
                request.getStreetAddress(),
                request.getWard(),
                request.getDistrict(),
                request.getProvince(),
                request.getFullAddress()
        );
        user.updateAddress(
                id,
                request.getRecipientName(),
                request.getPhone(),
                request.getProvince(),
                request.getDistrict(),
                request.getWard(),
                request.getStreetAddress(),
                fullAddr,
                request.isDefault()
        );
        User savedUser = userRepository.saveAndFlush(user);
        return toAddressDto(savedUser.findOwnedAddress(id));
    }

    @Transactional
    public void deleteAddress(Long id) {
        User user = securityUtils.getCurrentUserRequired();
        UserAddress target = user.findOwnedAddress(id);
        user.removeAddress(target);
        userRepository.saveAndFlush(user);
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

