package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.mapper.UserMapper;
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
 * while reading addresses exclusively through the User Aggregate Root and delegating DTO conversion to UserMapper.
 */
@Service
@RequiredArgsConstructor
public class AdminCustomerService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final UserMapper userMapper;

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
                .map(u -> {
                    CustomerOrderSummary summary = statsByUser.getOrDefault(u.getId(), CustomerOrderSummary.EMPTY);
                    return userMapper.toAdminCustomerSummaryDto(u, summary.totalOrders(), summary.totalSpent());
                })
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
        return userMapper.toAdminCustomerDetailDto(user, userOrders, totalSpent);
    }
}
