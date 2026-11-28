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
import com.fashionshop.be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Single Responsibility Service:
 * Manages Admin Customer directory, spending history, tier resolution, and account status moderation
 * while reading addresses exclusively through the User Aggregate Root.
 */
@Service
@RequiredArgsConstructor
public class AdminCustomerService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;

    private record CustomerOrderSummary(int totalOrders, BigDecimal totalSpent) {
        static final CustomerOrderSummary EMPTY = new CustomerOrderSummary(0, BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.CustomerDto> getAllCustomers() {
        List<User> customers = userRepository.findByRoleOrderByCreatedAtDesc(Role.CUSTOMER);
        if (customers.isEmpty()) {
            return List.of();
        }
        List<Long> userIds = customers.stream()
                .map(User::getId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, CustomerOrderSummary> statsByUser = loadOrderSummariesByUserIds(userIds);
        return customers.stream()
                .map(u -> buildCustomerDto(
                        u,
                        statsByUser.getOrDefault(u.getId(), CustomerOrderSummary.EMPTY),
                        List.of(),
                        List.of()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminDtos.CustomerDto getCustomerDetail(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND));
        return toCustomerDetailDto(user);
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
        return toCustomerDetailDto(userRepository.save(user));
    }

    private Map<Long, CustomerOrderSummary> loadOrderSummariesByUserIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, CustomerOrderSummary> summaries = new HashMap<>();
        for (Object[] row : orderRepository.summarizeOrdersByUserIds(userIds, OrderStatus.CANCELLED)) {
            if (row != null && row.length >= 3 && row[0] != null) {
                Long userId = ((Number) row[0]).longValue();
                int count = row[1] != null ? ((Number) row[1]).intValue() : 0;
                BigDecimal spent = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
                summaries.put(userId, new CustomerOrderSummary(count, spent));
            }
        }
        return summaries;
    }

    private AdminDtos.CustomerDto toCustomerDetailDto(User user) {
        List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        BigDecimal totalSpent = userOrders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<AdminDtos.CustomerAddressItemDto> addrs = user.getAddressesSorted().stream()
                .map(a -> AdminDtos.CustomerAddressItemDto.builder()
                        .id(a.getId())
                        .recipientName(a.getRecipientName())
                        .isDefault(a.isDefault())
                        .address(a.getFullAddress())
                        .phone(a.getPhone())
                        .build())
                .toList();

        List<AdminDtos.CustomerOrderHistoryDto> history = userOrders.stream()
                .map(o -> AdminDtos.CustomerOrderHistoryDto.builder()
                        .id(o.getOrderCode())
                        .date(SlugUtils.formatDate(o.getCreatedAt()))
                        .status(o.getStatus().name())
                        .total(SlugUtils.formatVnd(o.getTotalAmount()))
                        .items(o.getItems().size())
                        .build())
                .toList();

        return buildCustomerDto(user, new CustomerOrderSummary(userOrders.size(), totalSpent), addrs, history);
    }

    private AdminDtos.CustomerDto buildCustomerDto(
            User user,
            CustomerOrderSummary summary,
            List<AdminDtos.CustomerAddressItemDto> addrs,
            List<AdminDtos.CustomerOrderHistoryDto> history
    ) {
        String tier = CustomerTier.fromTotalSpent(summary.totalSpent()).getDisplayName();
        return AdminDtos.CustomerDto.builder()
                .id(String.valueOf(user.getId()))
                .numericId(user.getId())
                .name(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone() == null || user.getPhone().isBlank() ? "Chưa cập nhật" : user.getPhone())
                .gender(user.getGender() == null ? null : user.getGender().name())
                .dateOfBirth(user.getDateOfBirth() == null ? null : user.getDateOfBirth().toString())
                .orders(summary.totalOrders())
                .totalOrders(summary.totalOrders())
                .totalSpent(SlugUtils.formatVnd(summary.totalSpent()))
                .totalSpentRaw(summary.totalSpent())
                .tier(tier)
                .accountStatus(user.getStatus() == null ? UserStatus.ACTIVE.name() : user.getStatus().name())
                .joinedDate(SlugUtils.formatDate(user.getCreatedAt()))
                .addresses(addrs)
                .orderHistory(history)
                .build();
    }
}
