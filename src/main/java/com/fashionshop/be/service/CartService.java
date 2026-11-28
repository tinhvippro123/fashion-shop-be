package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Cart;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.dto.CartDtos;
import com.fashionshop.be.event.ProductVariantRemovedEvent;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.mapper.CartMapper;
import com.fashionshop.be.repository.CartRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CartService {

    private final CartRepository cartRepository;
    private final ProductVariantRepository productVariantRepository;
    private final SecurityUtils securityUtils;
    private final CartMapper cartMapper;

    @Transactional
    public Cart getOrCreateCart(User user) {
        return cartRepository.findByUserId(user.getId())
                .orElseGet(() -> cartRepository.save(Cart.builder().user(user).build()));
    }

    @Transactional
    public CartDtos.CartResponseDto getMyCart() {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);
        return cartMapper.toCartResponseDto(cart);
    }

    @Transactional
    public CartDtos.CartResponseDto addToCart(CartDtos.AddToCartRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        ProductVariant variant = productVariantRepository.findById(request.getVariantId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VARIANT_NOT_FOUND));

        cart.addOrIncreaseVariant(variant, request.getQuantity());
        Cart saved = cartRepository.saveAndFlush(cart);
        return cartMapper.toCartResponseDto(saved);
    }

    @Transactional
    public CartDtos.CartResponseDto updateCartItem(Long itemId, CartDtos.UpdateCartItemRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        cart.updateItemQuantity(itemId, request.getQuantity());
        Cart saved = cartRepository.saveAndFlush(cart);
        return cartMapper.toCartResponseDto(saved);
    }

    @Transactional
    public CartDtos.CartResponseDto removeCartItem(Long itemId) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        cart.removeItemById(itemId);
        Cart saved = cartRepository.saveAndFlush(cart);
        return cartMapper.toCartResponseDto(saved);
    }

    @Transactional
    public CartDtos.CartResponseDto clearCart() {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);
        cart.clear();
        Cart saved = cartRepository.saveAndFlush(cart);
        return cartMapper.toCartResponseDto(saved);
    }

    @EventListener
    @Transactional
    public void onProductVariantRemoved(ProductVariantRemovedEvent event) {
        if (event == null || event.variantIds().isEmpty()) {
            return;
        }
        List<Cart> affectedCarts = cartRepository.findAllContainingVariantIds(event.variantIds());
        for (Cart cart : affectedCarts) {
            if (cart.removeItemsByVariantIds(event.variantIds())) {
                cartRepository.saveAndFlush(cart);
            }
        }
    }

    @Transactional
    public CartDtos.CartResponseDto syncCart(CartDtos.SyncCartRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        if (request != null && request.getItems() != null && !request.getItems().isEmpty()) {
            java.util.Set<Long> variantIds = new java.util.LinkedHashSet<>();
            for (CartDtos.SyncCartItem syncItem : request.getItems()) {
                if (syncItem != null && syncItem.getVariantId() != null && syncItem.getQuantity() > 0) {
                    variantIds.add(syncItem.getVariantId());
                }
            }
            if (!variantIds.isEmpty()) {
                java.util.Map<Long, ProductVariant> variantsById = new java.util.HashMap<>();
                for (ProductVariant pv : productVariantRepository.findAllWithDetailsByIdIn(variantIds)) {
                    variantsById.put(pv.getId(), pv);
                }
                for (CartDtos.SyncCartItem syncItem : request.getItems()) {
                    if (syncItem == null || syncItem.getVariantId() == null || syncItem.getQuantity() <= 0) {
                        continue;
                    }
                    ProductVariant variant = variantsById.get(syncItem.getVariantId());
                    cart.syncVariant(variant, syncItem.getQuantity(), 50);
                }
                cart = cartRepository.saveAndFlush(cart);
            }
        }

        return cartMapper.toCartResponseDto(cart);
    }
}
