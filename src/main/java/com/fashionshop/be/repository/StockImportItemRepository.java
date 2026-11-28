package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.StockImportItem;
import org.springframework.data.repository.Repository;

/**
 * Read-Only Query Repository (UML Composition Encapsulation):
 * StockImportItem lifecycle is strictly owned by StockImport (cascade = ALL); this interface exposes zero save/delete mutators.
 */
public interface StockImportItemRepository extends Repository<StockImportItem, Long> {
    boolean existsByVariantId(Long variantId);
}

