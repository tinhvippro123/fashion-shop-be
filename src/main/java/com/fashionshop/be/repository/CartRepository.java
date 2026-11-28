package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.Cart;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {
    @EntityGraph(attributePaths = {
            "items",
            "items.variant",
            "items.variant.size",
            "items.variant.productColor",
            "items.variant.productColor.color",
            "items.variant.productColor.product"
    })
    Optional<Cart> findByUserId(Long userId);

    @Query("SELECT DISTINCT c FROM Cart c LEFT JOIN FETCH c.items ci LEFT JOIN FETCH ci.variant WHERE EXISTS ("
            + "SELECT 1 FROM CartItem x WHERE x.cart = c AND x.variant.id = :variantId)")
    List<Cart> findAllContainingVariantId(@Param("variantId") Long variantId);

    @Query("SELECT DISTINCT c FROM Cart c LEFT JOIN FETCH c.items ci LEFT JOIN FETCH ci.variant WHERE EXISTS ("
            + "SELECT 1 FROM CartItem x WHERE x.cart = c AND x.variant.id IN :variantIds)")
    List<Cart> findAllContainingVariantIds(@Param("variantIds") Collection<Long> variantIds);
}

