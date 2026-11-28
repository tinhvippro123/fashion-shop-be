package com.fashionshop.be.mapper;

import com.fashionshop.be.domain.entity.Cart;
import com.fashionshop.be.domain.entity.CartItem;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.dto.CartDtos;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Single Responsibility Mapper:
 * Converts Cart domain aggregates into API response DTOs with zero Repository dependencies.
 */
@Component
public class CartMapper {

    public CartDtos.CartResponseDto toCartResponseDto(Cart cart) {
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
