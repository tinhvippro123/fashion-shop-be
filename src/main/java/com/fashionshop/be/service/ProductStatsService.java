package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.mapper.CatalogMapper;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single Responsibility Query Collaborator:
 * Aggregates product rating statistics and sold-unit counts for both Storefront (CatalogService)
 * and Admin Portal (AdminProductService) without coupling Storefront to Admin services.
 */
@Service
@RequiredArgsConstructor
public class ProductStatsService {

    private final ReviewRepository reviewRepository;
    private final OrderItemRepository orderItemRepository;
    private final CatalogMapper catalogMapper;

    @Transactional(readOnly = true)
    public Map<Long, double[]> loadReviewStats() {
        return toReviewStatsMap(reviewRepository.findReviewStatsGrouped());
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> loadSoldMap() {
        return toSoldMap(orderItemRepository.findTotalSoldByProductGrouped(OrderStatus.CANCELLED));
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponseDto> mapProductsWithStats(List<Product> products, boolean includeAdminPayload) {
        if (products == null || products.isEmpty()) {
            return List.of();
        }
        Set<Long> productIds = products.stream()
                .filter(Objects::nonNull)
                .map(Product::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, double[]> reviewStats = productIds.isEmpty()
                ? Map.of()
                : toReviewStatsMap(reviewRepository.findReviewStatsByProductIds(productIds));
        Map<Long, Integer> soldMap = productIds.isEmpty()
                ? Map.of()
                : toSoldMap(orderItemRepository.findTotalSoldByProductIds(productIds, OrderStatus.CANCELLED));

        return products.stream()
                .filter(Objects::nonNull)
                .map(p -> {
                    double[] stat = reviewStats.get(p.getId());
                    double rating = stat != null ? stat[0] : 5.0;
                    int count = stat != null ? (int) stat[1] : 0;
                    return catalogMapper.toProductDto(p, includeAdminPayload, rating, count, soldMap.getOrDefault(p.getId(), 0));
                })
                .toList();
    }

    private Map<Long, double[]> toReviewStatsMap(Collection<Object[]> rows) {
        return rows.stream()
                .filter(row -> row != null && row.length >= 3 && row[0] != null)
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> {
                            int count = row[1] != null ? ((Number) row[1]).intValue() : 0;
                            double avg = row[2] != null ? Math.round(((Number) row[2]).doubleValue() * 10.0) / 10.0 : 5.0;
                            return new double[]{avg, count};
                        },
                        (existing, replacement) -> existing
                ));
    }

    private Map<Long, Integer> toSoldMap(Collection<Object[]> rows) {
        return rows.stream()
                .filter(row -> row != null && row.length >= 2 && row[0] != null && row[1] != null)
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> ((Number) row[1]).intValue(),
                        (existing, replacement) -> existing
                ));
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ProductResponseDto mapSingleProductWithStats(Product p, boolean includeAdminPayload) {
        if (p == null || p.getId() == null) {
            return catalogMapper.toProductDto(p, includeAdminPayload);
        }
        Double avg = reviewRepository.findAverageRatingByProductId(p.getId());
        double avgRating = avg == null ? 5.0 : Math.round(avg * 10.0) / 10.0;
        int reviewCount = (int) reviewRepository.countByProductIdAndIsVisibleTrue(p.getId());
        Integer sold = orderItemRepository.findTotalSoldByProductId(p.getId(), OrderStatus.CANCELLED);
        int soldCount = sold != null ? sold : 0;
        return catalogMapper.toProductDto(p, includeAdminPayload, avgRating, reviewCount, soldCount);
    }
}
