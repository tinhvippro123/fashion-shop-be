package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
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
        return reviewRepository.findReviewStatsGrouped().stream()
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

    @Transactional(readOnly = true)
    public Map<Long, Integer> loadSoldMap() {
        return orderItemRepository.findTotalSoldByProductGrouped(OrderStatus.CANCELLED).stream()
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
