package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.StockImport;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StockImportRepository extends JpaRepository<StockImport, Long> {
    @Override
    @EntityGraph(attributePaths = {
            "items",
            "items.variant",
            "items.variant.size",
            "items.variant.productColor",
            "items.variant.productColor.color",
            "items.variant.productColor.product"
    })
    Optional<StockImport> findById(Long id);

    @EntityGraph(attributePaths = {
            "items",
            "items.variant",
            "items.variant.size",
            "items.variant.productColor",
            "items.variant.productColor.color",
            "items.variant.productColor.product"
    })
    Optional<StockImport> findByImportCode(String importCode);

    @EntityGraph(attributePaths = {
            "items",
            "items.variant",
            "items.variant.size",
            "items.variant.productColor",
            "items.variant.productColor.color",
            "items.variant.productColor.product"
    })
    List<StockImport> findAllByOrderByCreatedAtDesc();
}

