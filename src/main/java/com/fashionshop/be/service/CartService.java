package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Cart;
import com.fashionshop.be.domain.entity.CartItem;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.dto.CartDtos;
import com.fashionshop.be.event.ProductVariantRemovedEvent;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.CartRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CartService {

    private final CartRepository cartRepository;
    private final ProductVariantRepository productVariantRepository;
    private final SecurityUtils securityUtils;

    @Transactional
    public Cart getOrCreateCart(User user) {
        return cartRepository.findByUserId(user.getId())
                .orElseGet(() -> cartRepository.save(Cart.builder().user(user).build()));
    }

    @Transactional
    public CartDtos.CartResponseDto getMyCart() {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);
        return toCartResponseDto(cart);
    }

    @Transactional
    public CartDtos.CartResponseDto addToCart(CartDtos.AddToCartRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        ProductVariant variant = productVariantRepository.findById(request.getVariantId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VARIANT_NOT_FOUND));

        cart.addOrIncreaseVariant(variant, request.getQuantity());
        Cart saved = cartRepository.saveAndFlush(cart);
        return toCartResponseDto(saved);
    }

    @Transactional
    public CartDtos.CartResponseDto updateCartItem(Long itemId, CartDtos.UpdateCartItemRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        cart.updateItemQuantity(itemId, request.getQuantity());
        Cart saved = cartRepository.saveAndFlush(cart);
        return toCartResponseDto(saved);
    }

    @Transactional
    public CartDtos.CartResponseDto removeCartItem(Long itemId) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        cart.removeItemById(itemId);
        Cart saved = cartRepository.saveAndFlush(cart);
        return toCartResponseDto(saved);
    }

    @Transactional
    public CartDtos.CartResponseDto clearCart() {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);
        cart.clear();
        Cart saved = cartRepository.saveAndFlush(cart);
        return toCartResponseDto(saved);
    }

    @EventListener
    @Transactional
    public void onProductVariantRemoved(ProductVariantRemovedEvent event) {
        if (event == null || event.variantId() == null) {
            return;
        }
        List<Cart> affectedCarts = cartRepository.findAllContainingVariantId(event.variantId());
        for (Cart cart : affectedCarts) {
            if (cart.removeItemsByVariantId(event.variantId())) {
                cartRepository.saveAndFlush(cart);
            }
        }
    }

    @Transactional
    public CartDtos.CartResponseDto syncCart(CartDtos.SyncCartRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Cart cart = getOrCreateCart(user);

        if (request != null && request.getItems() != null && !request.getItems().isEmpty()) {
            for (CartDtos.SyncCartItem syncItem : request.getItems()) {
                if (syncItem.getVariantId() == null || syncItem.getQuantity() <= 0) {
                    continue;
                }
                ProductVariant variant = productVariantRepository.findById(syncItem.getVariantId()).orElse(null);
                cart.syncVariant(variant, syncItem.getQuantity(), 50);
            }
            cart = cartRepository.saveAndFlush(cart);
        }

        return toCartResponseDto(cart);
    }

    private CartDtos.CartResponseDto toCartResponseDto(Cart cart) {
        List<CartDtos.CartItemDto> itemDtos = new ArrayList<>();

        for (CartItem item : cart.getItems()) {
            ProductVariant variant = item.getVariant();
            ProductColor pc = variant.getProductColor();
            Product product = pc.getProduct();

            BigDecimal basePrice = variant.getBaseSellingPrice();
            BigDecimal unitPrice = variant.getEffectivePrice();
            BigDecimal lineTotal = item.getLineTotal();
            String img = pc.getImages().isEmpty() ? "" : pc.getImages().get(0).getImageUrl();

            itemDtos.add(CartDtos.CartItemDto.builder()
                    .id(item.getId())
                    .variantId(variant.getId())
                    .productId(product.getId())
                    .productName(product.getName())
                    .productSlug(product.getSlug())
                    .colorId(pc.getId())
                    .colorName(pc.getColor().getName())
                    .sizeName(variant.getSize().getName())
                    .sku(variant.getSku())
                    .imageUrl(img)
                    .unitPrice(unitPrice)
                    .originalPrice(basePrice)
                    .discountPercent(product.getDiscountPercent())
                    .quantity(item.getQuantity())
                    .stock(variant.getStock())
                    .lineTotal(lineTotal)
                    .build());
        }

        // GRASP Information Expert: Cart aggregate computes its own totalItems and totalPrice
        return CartDtos.CartResponseDto.builder()
                .items(itemDtos)
                .totalItems(cart.getTotalItems())
                .totalPrice(cart.getTotalPrice())
                .build();
    }
}
