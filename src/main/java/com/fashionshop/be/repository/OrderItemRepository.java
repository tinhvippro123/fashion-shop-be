package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.OrderItem;
import com.fashionshop.be.domain.enums.OrderStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Read-Only Query Repository (UML Composition Encapsulation):
 * OrderItem lifecycle is strictly owned by Order (cascade = ALL); this interface exposes zero save/delete mutators
 * and serves exclusively read-only cross-aggregate projections (sold counts, verified-purchase checks, history guards).
 */
public interface OrderItemRepository extends Repository<OrderItem, Long> {

    @Query("SELECT oi.productId, COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi " +
            "WHERE oi.productId IS NOT NULL AND oi.order.status != :cancelledStatus " +
            "GROUP BY oi.productId")
    List<Object[]> findTotalSoldByProductGrouped(@Param("cancelledStatus") OrderStatus cancelledStatus);

    @Query("SELECT oi.productId, COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi " +
            "WHERE oi.productId IN :productIds AND oi.order.status != :cancelledStatus " +
            "GROUP BY oi.productId")
    List<Object[]> findTotalSoldByProductIds(
            @Param("productIds") java.util.Collection<Long> productIds,
            @Param("cancelledStatus") OrderStatus cancelledStatus);

    @Query("SELECT COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi " +
            "WHERE oi.productId = :productId AND oi.order.status != :cancelledStatus")
    Integer findTotalSoldByProductId(@Param("productId") Long productId, @Param("cancelledStatus") OrderStatus cancelledStatus);

    @Query("SELECT COUNT(oi) > 0 FROM OrderItem oi " +
            "WHERE oi.order.user.id = :userId " +
            "AND oi.productId = :productId " +
            "AND oi.order.status = :status")
    boolean hasUserPurchasedProduct(
            @Param("userId") Long userId,
            @Param("productId") Long productId,
            @Param("status") OrderStatus status);

    boolean existsByVariantId(Long variantId);

    @Query("SELECT DISTINCT oi.variant.id FROM OrderItem oi WHERE oi.variant.id IN :variantIds")
    java.util.Set<Long> findReferencedVariantIds(@Param("variantIds") java.util.Collection<Long> variantIds);
}

