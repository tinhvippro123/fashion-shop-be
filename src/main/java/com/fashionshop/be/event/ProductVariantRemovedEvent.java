package com.fashionshop.be.event;

/**
 * Immutable Domain Event (Observer Pattern & Aggregate Boundary Decoupling):
 * Published when an unreferenced ProductVariant is removed from a Product aggregate
 * so the Cart bounded context can purge matching items via the Cart Aggregate Root.
 */
public record ProductVariantRemovedEvent(Long variantId) {
}
