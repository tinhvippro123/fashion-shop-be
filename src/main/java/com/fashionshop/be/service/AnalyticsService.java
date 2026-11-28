package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.OrderItem;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.StockImport;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.StockImportRepository;
import com.fashionshop.be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final StockImportRepository stockImportRepository;

    @Transactional(readOnly = true)
    public AdminDtos.DashboardResponseDto getDashboardAndReports() {
        List<Order> allOrders = orderRepository.findAllByOrderByCreatedAtDesc();
        List<Order> validOrders = allOrders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .toList();

        BigDecimal totalRevenue = validOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCogs = validOrders.stream()
                .flatMap(o -> o.getItems().stream())
                .map(OrderItem::getTotalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalProfit = totalRevenue.subtract(totalCogs).max(BigDecimal.ZERO);

        BigDecimal totalImportCost = stockImportRepository.findAll().stream()
                .map(StockImport::getTotalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long customerCount = userRepository.countByRole(Role.CUSTOMER);
        long pendingCount = orderRepository.countByStatus(OrderStatus.PENDING);
        long completedItemsSold = validOrders.stream()
                .flatMap(o -> o.getItems().stream())
                .mapToLong(OrderItem::getQuantity)
                .sum();

        YearMonth currentYm = YearMonth.now();
        YearMonth previousYm = currentYm.minusMonths(1);

        List<Order> currentMonthValidOrders = validOrders.stream()
                .filter(o -> o.getCreatedAt() != null && YearMonth.from(o.getCreatedAt()).equals(currentYm))
                .toList();
        List<Order> previousMonthValidOrders = validOrders.stream()
                .filter(o -> o.getCreatedAt() != null && YearMonth.from(o.getCreatedAt()).equals(previousYm))
                .toList();

        BigDecimal currentMonthRev = currentMonthValidOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal previousMonthRev = previousMonthValidOrders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long currentMonthItems = currentMonthValidOrders.stream()
                .flatMap(o -> o.getItems().stream())
                .mapToLong(OrderItem::getQuantity)
                .sum();
        long previousMonthItems = previousMonthValidOrders.stream()
                .flatMap(o -> o.getItems().stream())
                .mapToLong(OrderItem::getQuantity)
                .sum();

        List< com.fashionshop.be.domain.entity.User > customers = userRepository.findByRoleOrderByCreatedAtDesc(Role.CUSTOMER);
        long currentMonthCustomers = customers.stream()
                .filter(u -> u.getCreatedAt() != null && YearMonth.from(u.getCreatedAt()).equals(currentYm))
                .count();
        long previousMonthCustomers = customers.stream()
                .filter(u -> u.getCreatedAt() != null && YearMonth.from(u.getCreatedAt()).equals(previousYm))
                .count();

        AdminDtos.DashboardStatsDto stats = AdminDtos.DashboardStatsDto.builder()
                .totalRevenue(totalRevenue)
                .totalProfit(totalProfit)
                .totalImportCost(totalImportCost)
                .revenueChange(calculateGrowthPercent(currentMonthRev, previousMonthRev))
                .newCustomers(customerCount)
                .customerChange(calculateGrowthPercent(BigDecimal.valueOf(currentMonthCustomers), BigDecimal.valueOf(previousMonthCustomers)))
                .totalOrders(allOrders.size())
                .orderChange(calculateGrowthPercent(BigDecimal.valueOf(currentMonthValidOrders.size()), BigDecimal.valueOf(previousMonthValidOrders.size())))
                .onlineSales(completedItemsSold)
                .onlineSalesChange((int) Math.round(calculateGrowthPercent(BigDecimal.valueOf(currentMonthItems), BigDecimal.valueOf(previousMonthItems))))
                .pendingOrders(pendingCount)
                .build();

        List<AdminDtos.RecentOrderSummaryDto> recentOrders = allOrders.stream()
                .limit(6)
                .map(o -> {
                    String mappedStatus = switch (o.getStatus()) {
                        case PENDING, PROCESSING -> "pending";
                        case SHIPPING -> "shipping";
                        case COMPLETED -> "completed";
                        case CANCELLED -> "cancelled";
                    };
                    String initials = buildInitials(o.getRecipientName());
                    return AdminDtos.RecentOrderSummaryDto.builder()
                            .id(o.getOrderCode())
                            .orderCode(o.getOrderCode())
                            .customerName(o.getRecipientName())
                            .date(SlugUtils.formatDate(o.getCreatedAt()))
                            .amount(o.getTotalAmount())
                            .status(mappedStatus)
                            .avatarFallback(initials)
                            .build();
                })
                .toList();

        // Build 6-month chart data
        List<AdminDtos.ChartPointDto> chartData = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = currentYm.minusMonths(i);
            List<Order> monthOrders = validOrders.stream()
                    .filter(o -> o.getCreatedAt() != null && YearMonth.from(o.getCreatedAt()).equals(ym))
                    .toList();

            BigDecimal monthRev = monthOrders.stream()
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal monthCost = monthOrders.stream()
                .flatMap(o -> o.getItems().stream())
                .map(OrderItem::getTotalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

            chartData.add(AdminDtos.ChartPointDto.builder()
                    .name("Thg " + ym.getMonthValue())
                    .total(monthRev)
                    .profit(monthRev.subtract(monthCost).max(BigDecimal.ZERO))
                    .orders(monthOrders.size())
                    .build());
        }

        // Category breakdown (batch-loaded to prevent N+1 queries)
        Set<Long> orderedProductIds = validOrders.stream()
                .flatMap(o -> o.getItems().stream())
                .map(OrderItem::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> categoryByProductId = productRepository.findAllById(orderedProductIds).stream()
                .collect(Collectors.toMap(
                        p -> p.getId(),
                        p -> p.getCategory() != null ? p.getCategory().getName() : "Khác",
                        (a, b) -> a
                ));

        Map<String, BigDecimal> catRevMap = new LinkedHashMap<>();
        Map<String, Long> catCountMap = new LinkedHashMap<>();
        for (Order o : validOrders) {
            for (OrderItem oi : o.getItems()) {
                String catName = oi.getProductId() == null
                        ? "Khác"
                        : categoryByProductId.getOrDefault(oi.getProductId(), "Khác");
                catRevMap.merge(catName, oi.getTotalPrice(), BigDecimal::add);
                catCountMap.merge(catName, (long) oi.getQuantity(), Long::sum);
            }
        }
        List<AdminDtos.CategoryShareDto> categorySales = catRevMap.entrySet().stream()
                .map(e -> AdminDtos.CategoryShareDto.builder()
                        .name(e.getKey())
                        .value(e.getValue())
                        .count(catCountMap.getOrDefault(e.getKey(), 0L))
                        .build())
                .toList();

        List<CatalogDtos.VariantDto> lowStockVariants = productVariantRepository
                .findByStockLessThanEqualOrderByStockAsc(5)
                .stream()
                .limit(10)
                .map(v -> {
                    ProductColor pc = v.getProductColor();
                    return CatalogDtos.VariantDto.builder()
                            .id(v.getId())
                            .sku(v.getSku())
                            .price(v.getPrice())
                            .costPrice(v.getCostPrice())
                            .stock(v.getStock())
                            .size(CatalogDtos.SizeDto.builder().id(v.getSize().getId()).name(v.getSize().getName()).build())
                            .colorName(pc.getColor().getName())
                            .productId(pc.getProduct().getId())
                            .productName(pc.getProduct().getName())
                            .build();
                })
                .toList();

        return AdminDtos.DashboardResponseDto.builder()
                .stats(stats)
                .recentOrders(recentOrders)
                .chartData(chartData)
                .categorySales(categorySales)
                .lowStockVariants(lowStockVariants)
                .build();
    }

    private double calculateGrowthPercent(BigDecimal current, BigDecimal previous) {
        BigDecimal safeCurrent = current != null ? current : BigDecimal.ZERO;
        BigDecimal safePrevious = previous != null ? previous : BigDecimal.ZERO;
        if (safePrevious.compareTo(BigDecimal.ZERO) <= 0) {
            return safeCurrent.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0;
        }
        return safeCurrent.subtract(safePrevious)
                .multiply(BigDecimal.valueOf(100))
                .divide(safePrevious, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private String buildInitials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "KH";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }
}

