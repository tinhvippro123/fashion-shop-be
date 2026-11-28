package com.fashionshop.be.mapper;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.UserAddress;
import com.fashionshop.be.domain.enums.CustomerTier;
import com.fashionshop.be.domain.enums.Gender;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.AuthDtos;
import com.fashionshop.be.service.SlugUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Pure Single Responsibility Mapper:
 * Converts User and UserAddress domain entities into Storefront & Admin API response DTOs with zero Repository dependencies.
 */
@Component
public class UserMapper {

    public AuthDtos.UserDto toUserDto(User user) {
        return AuthDtos.UserDto.builder()
                .id(String.valueOf(user.getId()))
                .name(user.getFullName())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone() == null ? "" : user.getPhone())
                .gender(user.getGender() == null ? Gender.FEMALE.name() : user.getGender().name())
                .dateOfBirth(user.getDateOfBirth() == null ? null : user.getDateOfBirth().toString())
                .avatar(user.getAvatarUrl())
                .role(user.getRole().name())
                .isAdmin(user.isAdmin())
                .status(user.getStatus().name())
                .build();
    }

    public AuthDtos.AddressDto toAddressDto(UserAddress a) {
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

    public AdminDtos.CustomerDto toAdminCustomerSummaryDto(User user, int totalOrders, BigDecimal totalSpent) {
        return buildAdminCustomerDto(user, totalOrders, totalSpent, List.of(), List.of());
    }

    public AdminDtos.CustomerDto toAdminCustomerDetailDto(User user, List<Order> userOrders, BigDecimal totalSpent) {
        List<Order> safeOrders = userOrders == null ? List.of() : userOrders;
        List<AdminDtos.CustomerAddressItemDto> addrs = user.getAddressesSorted().stream()
                .map(a -> AdminDtos.CustomerAddressItemDto.builder()
                        .id(a.getId())
                        .recipientName(a.getRecipientName())
                        .isDefault(a.isDefault())
                        .address(a.getFullAddress())
                        .phone(a.getPhone())
                        .build())
                .toList();

        List<AdminDtos.CustomerOrderHistoryDto> history = safeOrders.stream()
                .map(o -> AdminDtos.CustomerOrderHistoryDto.builder()
                        .id(o.getOrderCode())
                        .date(SlugUtils.formatDate(o.getCreatedAt()))
                        .status(o.getStatus().name())
                        .total(SlugUtils.formatVnd(o.getTotalAmount()))
                        .items(o.getItems().size())
                        .build())
                .toList();

        return buildAdminCustomerDto(user, safeOrders.size(), totalSpent, addrs, history);
    }

    private AdminDtos.CustomerDto buildAdminCustomerDto(
            User user,
            int totalOrders,
            BigDecimal totalSpent,
            List<AdminDtos.CustomerAddressItemDto> addrs,
            List<AdminDtos.CustomerOrderHistoryDto> history
    ) {
        BigDecimal resolvedSpent = totalSpent == null ? BigDecimal.ZERO : totalSpent;
        String tier = CustomerTier.fromTotalSpent(resolvedSpent).getDisplayName();
        return AdminDtos.CustomerDto.builder()
                .id(String.valueOf(user.getId()))
                .numericId(user.getId())
                .name(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone() == null || user.getPhone().isBlank() ? "Chưa cập nhật" : user.getPhone())
                .gender(user.getGender() == null ? null : user.getGender().name())
                .dateOfBirth(user.getDateOfBirth() == null ? null : user.getDateOfBirth().toString())
                .orders(totalOrders)
                .totalOrders(totalOrders)
                .totalSpent(SlugUtils.formatVnd(resolvedSpent))
                .totalSpentRaw(resolvedSpent)
                .tier(tier)
                .accountStatus(user.getStatus() == null ? UserStatus.ACTIVE.name() : user.getStatus().name())
                .joinedDate(SlugUtils.formatDate(user.getCreatedAt()))
                .addresses(addrs)
                .orderHistory(history)
                .build();
    }
}
