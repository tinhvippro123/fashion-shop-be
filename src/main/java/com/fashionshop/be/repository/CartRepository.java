package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {
    Optional<Cart> findByUserId(Long userId);

    @Query("SELECT DISTINCT c FROM Cart c LEFT JOIN FETCH c.items WHERE EXISTS ("
            + "SELECT 1 FROM CartItem ci WHERE ci.cart = c AND ci.variant.id = :variantId)")
    List<Cart> findAllContainingVariantId(@Param("variantId") Long variantId);
}

