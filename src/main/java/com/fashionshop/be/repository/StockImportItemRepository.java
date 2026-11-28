package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.StockImportItem;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Set;

/**
 * Read-Only Query Repository (UML Composition Encapsulation):
 * StockImportItem lifecycle is strictly owned by StockImport (cascade = ALL); this interface exposes zero save/delete mutators.
 */
public interface StockImportItemRepository extends Repository<StockImportItem, Long> {
    boolean existsByVariantId(Long variantId);

    @Query("SELECT DISTINCT sii.variant.id FROM StockImportItem sii WHERE sii.variant.id IN :variantIds")
    Set<Long> findReferencedVariantIds(@Param("variantIds") Collection<Long> variantIds);
}

