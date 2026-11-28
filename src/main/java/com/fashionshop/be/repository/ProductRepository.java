package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = {"category"})
    Optional<Product> findBySlug(String slug);

    @EntityGraph(attributePaths = {"category"})
    Optional<Product> findFirstBySkuPrefixIgnoreCase(String skuPrefix);

    boolean existsBySlug(String slug);

    @EntityGraph(attributePaths = {"category"})
    List<Product> findByIsActiveTrueOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"category"})
    List<Product> findAllByOrderByCreatedAtDesc();

    long countByCategoryId(Long categoryId);

    @Query("SELECT p.category.id, COUNT(p) FROM Product p GROUP BY p.category.id")
    List<Object[]> countProductsGroupedByCategoryId();
}

