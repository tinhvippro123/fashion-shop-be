package com.fashionshop.be.repository;

import com.fashionshop.be.domain.entity.ProductVariant;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {
    @Override
    @EntityGraph(attributePaths = {
            "size",
            "productColor",
            "productColor.color",
            "productColor.product",
            "productColor.images"
    })
    Optional<ProductVariant> findById(Long id);

    Optional<ProductVariant> findBySkuIgnoreCase(String sku);
    boolean existsBySkuIgnoreCase(String sku);
    boolean existsBySizeId(Long sizeId);

    @EntityGraph(attributePaths = {
            "size",
            "productColor",
            "productColor.color",
            "productColor.product",
            "productColor.images"
    })
    List<ProductVariant> findByStockLessThanEqualOrderByStockAsc(int threshold);

    @EntityGraph(attributePaths = {
            "size",
            "productColor",
            "productColor.color",
            "productColor.product",
            "productColor.images"
    })
    @Query("SELECT pv FROM ProductVariant pv ORDER BY pv.id ASC")
    List<ProductVariant> findAllWithDetails();

    @EntityGraph(attributePaths = {
            "size",
            "productColor",
            "productColor.color",
            "productColor.product",
            "productColor.images"
    })
    @Query("SELECT pv FROM ProductVariant pv WHERE pv.id IN :ids")
    List<ProductVariant> findAllWithDetailsByIdIn(@Param("ids") Collection<Long> ids);

    @Query("SELECT UPPER(pv.sku) FROM ProductVariant pv WHERE UPPER(pv.sku) IN :upperSkus")
    Set<String> findExistingUpperSkusIn(@Param("upperSkus") Collection<String> upperSkus);

    @EntityGraph(attributePaths = {
            "size",
            "productColor",
            "productColor.color",
            "productColor.product"
    })
    @Query("SELECT pv FROM ProductVariant pv WHERE UPPER(pv.sku) IN :upperSkus")
    List<ProductVariant> findAllWithDetailsByUpperSkuIn(@Param("upperSkus") Collection<String> upperSkus);

    /**
     * Khóa bi quan (Pessimistic Write Lock - SELECT ... FOR UPDATE)
     * Ngăn chặn hoàn toàn hiện tượng Race Condition khi 2 khách hàng cùng đặt mua 1 sản phẩm tại cùng 1 tích tắc.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pv FROM ProductVariant pv WHERE pv.id = :id")
    Optional<ProductVariant> findByIdForUpdate(@Param("id") Long id);

    /**
     * Batch Pessimistic Write Lock ordered by ID ASC:
     * Eliminates per-item N+1 SELECT ... FOR UPDATE queries and prevents AB/BA deadlocks on concurrent multi-item orders.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pv FROM ProductVariant pv WHERE pv.id IN :ids ORDER BY pv.id ASC")
    List<ProductVariant> findAllByIdInForUpdate(@Param("ids") Collection<Long> ids);
}

