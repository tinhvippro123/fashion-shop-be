package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.CustomerTier;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.UserAddressRepository;
import com.fashionshop.be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Single Responsibility Service:
 * Manages Admin Customer directory, spending history, tier resolution, and account status moderation.
 */
@Service
@RequiredArgsConstructor
public class AdminCustomerService {

    private final UserRepository userRepository;
    private final UserAddressRepository userAddressRepository;
    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public List<AdminDtos.CustomerDto> getAllCustomers() {
        return userRepository.findByRoleOrderByCreatedAtDesc(Role.CUSTOMER)
                .stream()
                .map(u -> toCustomerDto(u, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminDtos.CustomerDto getCustomerDetail(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND));
        return toCustomerDto(user, true);
    }

    @Transactional
    public AdminDtos.CustomerDto toggleCustomerStatus(Long id, String status) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND));
        if ("BANNED".equalsIgnoreCase(status)) {
            user.lockAccount();
        } else {
            user.unlockAccount();
        }
        return toCustomerDto(userRepository.save(user), true);
    }

    private AdminDtos.CustomerDto toCustomerDto(User user, boolean includeDetails) {
        List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        BigDecimal totalSpent = userOrders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String tier = CustomerTier.fromTotalSpent(totalSpent).getDisplayName();

        List<AdminDtos.CustomerAddressItemDto> addrs = includeDetails
                ? userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId()).stream()
                .map(a -> AdminDtos.CustomerAddressItemDto.builder()
                        .id(a.getId())
                        .recipientName(a.getRecipientName())
                        .isDefault(a.isDefault())
                        .address(a.getFullAddress())
                        .phone(a.getPhone())
                        .build())
                .toList()
                : List.of();

        List<AdminDtos.CustomerOrderHistoryDto> history = includeDetails
                ? userOrders.stream()
                .map(o -> AdminDtos.CustomerOrderHistoryDto.builder()
                        .id(o.getOrderCode())
                        .date(SlugUtils.formatDate(o.getCreatedAt()))
                        .status(o.getStatus().name())
                        .total(SlugUtils.formatVnd(o.getTotalAmount()))
                        .items(o.getItems().size())
                        .build())
                .toList()
                : List.of();

        return AdminDtos.CustomerDto.builder()
                .id(String.valueOf(user.getId()))
                .numericId(user.getId())
                .name(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone() == null || user.getPhone().isBlank() ? "Chưa cập nhật" : user.getPhone())
                .gender(user.getGender())
                .dateOfBirth(user.getDateOfBirth() == null ? null : user.getDateOfBirth().toString())
                .orders(userOrders.size())
                .totalOrders(userOrders.size())
                .totalSpent(SlugUtils.formatVnd(totalSpent))
                .totalSpentRaw(totalSpent)
                .tier(tier)
                .accountStatus(user.getStatus() == null ? UserStatus.ACTIVE.name() : user.getStatus().name())
                .joinedDate(SlugUtils.formatDate(user.getCreatedAt()))
                .addresses(addrs)
                .orderHistory(history)
                .build();
    }
}
