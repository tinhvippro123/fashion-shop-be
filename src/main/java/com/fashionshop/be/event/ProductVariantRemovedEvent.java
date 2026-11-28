package com.fashionshop.be.event;

import java.util.Collection;
import java.util.Set;

/**
 * Immutable Domain Event (Observer Pattern & Aggregate Boundary Decoupling):
 * Published when unreferenced ProductVariants are removed from a Product aggregate
 * so the Cart bounded context can purge matching items in a single batch via the Cart Aggregate Root.
 */
public record ProductVariantRemovedEvent(Set<Long> variantIds) {

    public ProductVariantRemovedEvent {
        variantIds = (variantIds == null || variantIds.isEmpty()) ? Set.of() : Set.copyOf(variantIds);
    }

    public ProductVariantRemovedEvent(Long variantId) {
        this(variantId == null ? Set.of() : Set.of(variantId));
    }

    public static ProductVariantRemovedEvent of(Collection<Long> ids) {
        return new ProductVariantRemovedEvent(ids == null ? Set.of() : Set.copyOf(ids));
    }

    public Long variantId() {
        return variantIds.isEmpty() ? null : variantIds.iterator().next();
    }
}
