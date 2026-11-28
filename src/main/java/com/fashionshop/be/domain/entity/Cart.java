package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "carts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cart extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<CartItem> items = new ArrayList<>();

    @Builder
    private Cart(User user) {
        this.user = user;
        this.items = new ArrayList<>();
    }

    public List<CartItem> getItems() {
        return Collections.unmodifiableList(this.items);
    }

    public void addItem(CartItem item) {
        item.assignToCart(this);
        this.items.add(item);
    }

    public void removeItem(CartItem item) {
        this.items.remove(item);
        item.assignToCart(null);
    }

    public CartItem addOrIncreaseVariant(ProductVariant variant, int requestedQuantity) {
        if (variant == null) {
            throw new ResourceNotFoundException(ErrorCode.VARIANT_NOT_FOUND);
        }
        variant.ensureAvailableForSale();
        if (variant.getStock() <= 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_STOCK);
        }

        int normalizedQty = Math.max(1, requestedQuantity);
        int availableStock = variant.getStock();
        CartItem existing = findItemByVariant(variant);
        if (existing != null) {
            existing.increaseQuantityCapped(normalizedQty, availableStock);
            return existing;
        }

        CartItem newItem = CartItem.builder()
                .cart(this)
                .variant(variant)
                .quantity(1)
                .build();
        newItem.updateQuantityCapped(normalizedQty, availableStock);
        addItem(newItem);
        return newItem;
    }

    public void syncVariant(ProductVariant variant, int requestedQuantity, int maxPerLineCap) {
        if (variant == null || requestedQuantity <= 0 || variant.getStock() <= 0 || !variant.isAvailableForSale()) {
            return;
        }
        int maxQty = Math.min(maxPerLineCap, variant.getStock());
        CartItem existing = findItemByVariant(variant);
        if (existing != null) {
            existing.updateQuantityCapped(Math.max(existing.getQuantity(), requestedQuantity), maxQty);
        } else {
            CartItem newItem = CartItem.builder()
                    .cart(this)
                    .variant(variant)
                    .quantity(1)
                    .build();
            newItem.updateQuantityCapped(requestedQuantity, maxQty);
            addItem(newItem);
        }
    }

    public void updateItemQuantity(Long itemId, int requestedQuantity) {
        CartItem item = findOwnedItem(itemId);
        if (requestedQuantity <= 0) {
            removeItem(item);
        } else {
            item.updateQuantityCapped(requestedQuantity, item.getVariant().getStock());
        }
    }

    public void removeItemById(Long itemId) {
        CartItem item = findOwnedItem(itemId);
        removeItem(item);
    }

    public boolean removeItemsByVariantId(Long variantId) {
        if (variantId == null) {
            return false;
        }
        return removeItemsByVariantIds(Collections.singleton(variantId));
    }

    public boolean removeItemsByVariantIds(java.util.Collection<Long> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) {
            return false;
        }
        boolean removed = false;
        Iterator<CartItem> iterator = this.items.iterator();
        while (iterator.hasNext()) {
            CartItem item = iterator.next();
            if (item.getVariant() != null
                    && item.getVariant().getId() != null
                    && variantIds.contains(item.getVariant().getId())) {
                iterator.remove();
                item.assignToCart(null);
                removed = true;
            }
        }
        return removed;
    }

    private CartItem findItemByVariant(ProductVariant targetVariant) {
        for (CartItem item : this.items) {
            ProductVariant existingVariant = item.getVariant();
            if (existingVariant == targetVariant
                    || (existingVariant != null && targetVariant.getId() != null
                    && targetVariant.getId().equals(existingVariant.getId()))) {
                return item;
            }
        }
        return null;
    }

    private CartItem findOwnedItem(Long itemId) {
        if (itemId == null) {
            throw new ResourceNotFoundException(ErrorCode.CART_ITEM_NOT_FOUND);
        }
        return this.items.stream()
                .filter(i -> Objects.equals(i.getId(), itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CART_ITEM_NOT_FOUND));
    }

    public void clear() {
        this.items.clear();
    }

    public int getTotalItems() {
        return this.items.stream()
                .mapToInt(CartItem::getQuantity)
                .sum();
    }

    public BigDecimal getTotalPrice() {
        return this.items.stream()
                .map(CartItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
