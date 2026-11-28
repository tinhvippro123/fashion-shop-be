package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.OrderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @EntityGraph(attributePaths = {"user"})
    Optional<Order> findByOrderCodeIgnoreCase(String orderCode);

    @EntityGraph(attributePaths = {"user"})
    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<Order> findAllByOrderByCreatedAtDesc();

    long countByStatus(OrderStatus status);

    @Query("SELECT o.user.id, COUNT(o.id), " +
            "SUM(CASE WHEN o.status != :cancelledStatus THEN o.totalAmount END) " +
            "FROM Order o WHERE o.user.id IN :userIds GROUP BY o.user.id")
    List<Object[]> summarizeOrdersByUserIds(
            @Param("userIds") Collection<Long> userIds,
            @Param("cancelledStatus") OrderStatus cancelledStatus
    );
}

