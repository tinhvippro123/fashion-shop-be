package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.OrderItem;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Single Responsibility Mapper:
 * Converts Order domain aggregates into API response DTOs independently of OrderService workflow logic.
 */
@Component
@RequiredArgsConstructor
public class OrderMapper {

    private final ProductRepository productRepository;
    private final ReviewRepository reviewRepository;

    public OrderDtos.OrderResponseDto toOrderDto(Order order) {
        String methodLabel = order.getPaymentMethod() != null
                ? order.getPaymentMethod().getDisplayName()
                : PaymentMethod.COD.getDisplayName();
        String paymentLabel = switch (order.getPaymentStatus()) {
            case PAID -> "Đã thanh toán (" + methodLabel + ")";
            case REFUNDED -> "Đã hoàn tiền";
            case UNPAID -> "Chưa thanh toán (" + methodLabel + ")";
        };

        Set<Long> reviewedProductIds = Collections.emptySet();
        if (order.getUser() != null) {
            reviewedProductIds = new HashSet<>(reviewRepository.findReviewedProductIdsByUserId(order.getUser().getId()));
        }
        final Set<Long> finalReviewedIds = reviewedProductIds;

        List<OrderDtos.OrderItemDto> items = order.getItems().stream()
                .map(i -> OrderDtos.OrderItemDto.builder()
                        .id(String.valueOf(i.getId()))
                        .variantId(i.getVariant() == null ? null : i.getVariant().getId())
                        .productId(i.getProductId())
                        .productSlug(resolveProductSlug(i))
                        .name(i.getProductName())
                        .image(i.getImageUrl() == null ? "" : i.getImageUrl())
                        .variantInfo("Màu: " + i.getColorName() + " | Size: " + i.getSizeName())
                        .colorName(i.getColorName())
                        .sizeName(i.getSizeName())
                        .sku(i.getSku())
                        .price(i.getUnitPrice())
                        .costPrice(i.getCostPrice())
                        .quantity(i.getQuantity())
                        .totalPrice(i.getTotalPrice())
                        .isReviewed(i.getProductId() != null && finalReviewedIds.contains(i.getProductId()))
                        .build())
                .toList();

        List<OrderDtos.AppliedPromotionDto> appliedPromotions =
                (order.getVoucherCode() != null && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0)
                        ? List.of(OrderDtos.AppliedPromotionDto.builder()
                        .id(order.getVoucherCode())
                        .name("Mã giảm giá " + order.getVoucherCode())
                        .code(order.getVoucherCode())
                        .discountAmount(order.getDiscountAmount())
                        .build())
                        : List.of();

        String confirmedAt = order.getConfirmedAt() != null ? SlugUtils.formatDateTime(order.getConfirmedAt()) : null;
        String shippingAt = order.getShippingAt() != null ? SlugUtils.formatDateTime(order.getShippingAt()) : null;
        String completedAt = order.getCompletedAt() != null ? SlugUtils.formatDateTime(order.getCompletedAt()) : null;
        String cancelledAt = order.getCancelledAt() != null ? SlugUtils.formatDateTime(order.getCancelledAt()) : null;

        if (confirmedAt == null && (order.getStatus() == OrderStatus.PROCESSING || order.getStatus() == OrderStatus.SHIPPING || order.getStatus() == OrderStatus.COMPLETED)) {
            confirmedAt = (order.getStatus() == OrderStatus.PROCESSING && order.getUpdatedAt() != null)
                    ? SlugUtils.formatDateTime(order.getUpdatedAt())
                    : SlugUtils.formatDateTime(order.getCreatedAt());
        }
        if (shippingAt == null && (order.getStatus() == OrderStatus.SHIPPING || order.getStatus() == OrderStatus.COMPLETED)) {
            shippingAt = SlugUtils.formatDateTime(order.getUpdatedAt() != null ? order.getUpdatedAt() : order.getCreatedAt());
        }
        if (completedAt == null && order.getStatus() == OrderStatus.COMPLETED) {
            completedAt = SlugUtils.formatDateTime(order.getUpdatedAt() != null ? order.getUpdatedAt() : order.getCreatedAt());
        }
        if (cancelledAt == null && order.getStatus() == OrderStatus.CANCELLED) {
            cancelledAt = SlugUtils.formatDateTime(order.getUpdatedAt() != null ? order.getUpdatedAt() : order.getCreatedAt());
        }

        String resolvedEmail = order.getRecipientEmail();
        if (resolvedEmail == null && order.getUser() != null) {
            resolvedEmail = order.getUser().getEmail();
        }

        return OrderDtos.OrderResponseDto.builder()
                .id(order.getOrderCode())
                .numericId(order.getId())
                .orderCode(order.getOrderCode())
                .customerName(order.getRecipientName())
                .customerEmail(resolvedEmail)
                .customerPhone(order.getRecipientPhone())
                .date(SlugUtils.formatDate(order.getCreatedAt()))
                .createdAt(SlugUtils.formatDateTime(order.getCreatedAt()))
                .updatedAt(order.getUpdatedAt() != null ? SlugUtils.formatDateTime(order.getUpdatedAt()) : SlugUtils.formatDateTime(order.getCreatedAt()))
                .confirmedAt(confirmedAt)
                .shippingAt(shippingAt)
                .completedAt(completedAt)
                .cancelledAt(cancelledAt)
                .status(order.getStatus().name())
                .paymentStatus(order.getPaymentStatus().name())
                .paymentMethod(order.getPaymentMethod().name())
                .payment(paymentLabel)
                .total(SlugUtils.formatVnd(order.getTotalAmount()))
                .subtotal(order.getSubtotal())
                .shippingFee(order.getShippingFee())
                .discount(order.getDiscountAmount())
                .totalAmount(order.getTotalAmount())
                .voucherCode(order.getVoucherCode())
                .note(order.getNote())
                .cancelReason(order.getCancelReason())
                .items(items)
                .appliedPromotions(appliedPromotions)
                .customer(OrderDtos.CustomerInfoDto.builder()
                        .id(order.getUser() == null ? null : String.valueOf(order.getUser().getId()))
                        .name(order.getRecipientName())
                        .type(order.getUser() == null ? "Khách vãng lai" : "Thành viên LUXE")
                        .email(resolvedEmail == null ? "—" : resolvedEmail)
                        .phone(order.getRecipientPhone())
                        .build())
                .shipping(OrderDtos.ShippingInfoDto.builder()
                        .address(order.getShippingAddress())
                        .method("Giao hàng tiêu chuẩn LUXE Express")
                        .code("LX" + String.format("%06d", order.getId() == null ? 1 : order.getId()))
                        .build())
                .build();
    }

    private String resolveProductSlug(OrderItem item) {
        if (item.getProductSlug() != null && !item.getProductSlug().isBlank()) {
            return item.getProductSlug();
        }
        if (item.getVariant() != null && item.getVariant().getProductColor() != null
                && item.getVariant().getProductColor().getProduct() != null) {
            return CatalogMapper.buildProductSlug(item.getVariant().getProductColor().getProduct());
        }
        if (item.getProductId() != null) {
            return productRepository.findById(item.getProductId()).map(CatalogMapper::buildProductSlug).orElse(null);
        }
        return null;
    }
}
