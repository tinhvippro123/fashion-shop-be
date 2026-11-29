package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.OrderItem;
import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.ProductColor;
import com.fashionshop.be.domain.entity.ProductVariant;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ForbiddenException;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.exception.UnauthorizedException;
import com.fashionshop.be.mapper.CatalogMapper;
import com.fashionshop.be.mapper.OrderMapper;
import com.fashionshop.be.pattern.discount.DiscountStrategy;
import com.fashionshop.be.pattern.discount.DiscountStrategyFactory;
import com.fashionshop.be.pattern.payment.PaymentInitResult;
import com.fashionshop.be.pattern.payment.PaymentStrategy;
import com.fashionshop.be.pattern.payment.PaymentStrategyFactory;
import com.fashionshop.be.repository.CartRepository;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.ReviewRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.repository.VoucherRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final BigDecimal DEFAULT_SHIPPING_FEE = new BigDecimal("30000");

    private final OrderRepository orderRepository;
    private final ProductVariantRepository productVariantRepository;
    private final VoucherRepository voucherRepository;
    private final ReviewRepository reviewRepository;
    private final DiscountStrategyFactory discountStrategyFactory;
    private final PaymentStrategyFactory paymentStrategyFactory;
    private final SecurityUtils securityUtils;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final OrderMapper orderMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public OrderDtos.OrderResponseDto createOrder(OrderDtos.CreateOrderRequest request) {
        return createOrder(request, "127.0.0.1");
    }

    @Transactional
    public OrderDtos.OrderResponseDto createOrder(OrderDtos.CreateOrderRequest request, String clientIp) {
        User currentUser = securityUtils.getCurrentUserOptional().orElse(null);

        PaymentMethod paymentMethod = PaymentMethod.fromString(request.getPaymentMethod());
        String orderCode = Order.generateOrderCode(LocalDateTime.now());

        String recipientPhone = request.getRecipientPhone() != null ? request.getRecipientPhone().trim() : "";

        if (currentUser != null && currentUser.fillPhoneIfAbsent(recipientPhone)) {
            userRepository.save(currentUser);
        }

        String normalizedRecipientName = SlugUtils.normalizePersonName(request.getRecipientName());

        if (currentUser != null && request.getShippingAddress() != null && !request.getShippingAddress().isBlank()) {
            saveShippingAddressToUserBookIfNotExists(currentUser, normalizedRecipientName, recipientPhone,
                    request.getShippingAddress());
        }

        Order order = Order.builder()
                .orderCode(orderCode)
                .user(currentUser)
                .recipientName(normalizedRecipientName)
                .recipientPhone(recipientPhone)
                .recipientEmail(request.getRecipientEmail() != null && !request.getRecipientEmail().isBlank()
                        ? request.getRecipientEmail().trim()
                        : (currentUser == null ? null : currentUser.getEmail()))
                .shippingAddress(request.getShippingAddress().trim())
                .paymentMethod(paymentMethod)
                .paymentStatus(PaymentStatus.UNPAID)
                .status(OrderStatus.PENDING)
                .note(request.getNote())
                .build();

        Set<Long> requestedVariantIds = request.getItems().stream()
                .map(OrderDtos.CreateOrderItemRequest::getVariantId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(java.util.TreeSet::new));

        if (!requestedVariantIds.isEmpty()) {
            productVariantRepository.findAllByIdInForUpdate(requestedVariantIds);
        }
        Map<Long, ProductVariant> variantsById = requestedVariantIds.isEmpty()
                ? Map.of()
                : productVariantRepository.findAllWithDetailsByIdIn(requestedVariantIds).stream()
                        .collect(Collectors.toMap(ProductVariant::getId, pv -> pv));

        for (OrderDtos.CreateOrderItemRequest itemReq : request.getItems()) {
            ProductVariant variant = variantsById.get(itemReq.getVariantId());
            if (variant == null) {
                throw new ResourceNotFoundException(ErrorCode.VARIANT_NOT_FOUND);
            }

            // OOP Encapsulation & Information Expert: ProductVariant validates sale
            // availability before deducting stock
            variant.deductStock(itemReq.getQuantity());

            ProductColor pc = variant.getProductColor();
            Product product = pc.getProduct();

            // GRASP Information Expert: ProductVariant calculates effective price;
            // OrderItem calculates line total
            BigDecimal effectiveUnitPrice = variant.getEffectivePrice();
            String img = pc.getImages().isEmpty() ? "" : pc.getImages().get(0).getImageUrl();

            order.addItem(OrderItem.builder()
                    .variant(variant)
                    .productId(product.getId())
                    .productSlug(CatalogMapper.buildProductSlug(product))
                    .productName(product.getName())
                    .colorName(pc.getColor().getName())
                    .sizeName(variant.getSize().getName())
                    .sku(variant.getSku())
                    .imageUrl(img)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(effectiveUnitPrice)
                    .costPrice(variant.getCostPrice() == null ? BigDecimal.ZERO : variant.getCostPrice())
                    .build());
        }

        order.recalculateTotals(DEFAULT_SHIPPING_FEE, BigDecimal.ZERO);

        BigDecimal discountAmount = BigDecimal.ZERO;
        if (request.getVoucherCode() != null && !request.getVoucherCode().isBlank()) {
            Voucher voucher = voucherRepository.findByCodeIgnoreCaseForUpdate(request.getVoucherCode().trim())
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VOUCHER_NOT_FOUND));

            voucher.validateApplicable(order.getSubtotal(), LocalDateTime.now());
            DiscountStrategy strategy = discountStrategyFactory.getStrategy(voucher.getDiscountType());
            discountAmount = strategy.calculateDiscount(order.getSubtotal(), voucher);
            voucher.consumeUsage();
            voucherRepository.save(voucher);
            order.applyVoucherCode(voucher.getCode());
        }

        order.recalculateTotals(DEFAULT_SHIPPING_FEE, discountAmount);
        Order saved = orderRepository.save(order);

        if (currentUser != null) {
            cartRepository.findByUserId(currentUser.getId()).ifPresent(c -> {
                c.clear();
                cartRepository.save(c);
            });
        }

        OrderDtos.OrderResponseDto dto = mapSingleOrder(saved);
        PaymentStrategy paymentStrategy = paymentStrategyFactory.getStrategy(saved.getPaymentMethod());
        PaymentInitResult paymentResult = paymentStrategy.initiatePayment(
                saved,
                (clientIp == null || clientIp.isBlank()) ? "127.0.0.1" : clientIp);
        if (paymentResult.requiresRedirect()) {
            dto.setPaymentUrl(paymentResult.redirectUrl());
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.OrderResponseDto> getMyOrders() {
        User user = securityUtils.getCurrentUserRequired();
        Set<Long> reviewedProductIds = new HashSet<>(reviewRepository.findReviewedProductIdsByUserId(user.getId()));
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(order -> orderMapper.toOrderDto(order, reviewedProductIds))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponseDto getOrderByIdOrCode(String idOrCode) {
        Order order = resolveOrder(idOrCode);
        User currentUser = securityUtils.getCurrentUserOptional().orElse(null);
        if (currentUser == null) {
            if (!order.getOrderCode().equalsIgnoreCase(idOrCode.trim())) {
                throw new UnauthorizedException(ErrorCode.UNAUTHENTICATED);
            }
            return mapSingleOrder(order);
        }
        if (!currentUser.isAdmin()
                && order.getUser() != null
                && !order.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN);
        }
        return mapSingleOrder(order, currentUser.isAdmin());
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponseDto getAdminOrderDetail(String idOrCode) {
        Order order = resolveOrder(idOrCode);
        return mapSingleOrder(order, true);
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponseDto trackOrder(String orderCode, String phone) {
        if (orderCode == null || orderCode.isBlank()) {
            throw new BusinessException(ErrorCode.ORDER_CODE_EMPTY);
        }
        if (phone == null || phone.isBlank()) {
            throw new BusinessException(ErrorCode.ORDER_PHONE_EMPTY);
        }
        Order order = orderRepository.findByOrderCodeIgnoreCase(orderCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ORDER_NOT_FOUND));
        order.verifyTrackingPhone(phone);
        return mapSingleOrder(order);
    }

    @Transactional
    public OrderDtos.OrderResponseDto cancelMyOrder(String idOrCode, String reason) {
        User currentUser = securityUtils.getCurrentUserRequired();
        Order order = resolveOrder(idOrCode);
        order.cancelByCustomer(currentUser, reason);
        return persistStateChangeAndNotify(order);
    }

    @Transactional
    public OrderDtos.OrderResponseDto cancelUnpaidOrder(String idOrCode, String reason) {
        User currentUser = securityUtils.getCurrentUserRequired();
        Order order = resolveOrder(idOrCode);
        order.cancelUnpaidCheckout(currentUser, reason);
        return persistStateChangeAndNotify(order);
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.OrderResponseDto> getAllAdminOrders() {
        List<Order> orders = orderRepository.findAllByOrderByCreatedAtDesc();
        Set<Long> userIds = orders.stream()
                .map(Order::getUser)
                .filter(Objects::nonNull)
                .map(User::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, Set<Long>> reviewedByUser = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (Object[] row : reviewRepository.findReviewedProductPairsByUserIds(userIds)) {
                if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                    Long uId = ((Number) row[0]).longValue();
                    Long pId = ((Number) row[1]).longValue();
                    reviewedByUser.computeIfAbsent(uId, k -> new HashSet<>()).add(pId);
                }
            }
        }

        return orders.stream()
                .map(order -> {
                    Set<Long> reviewedIds = (order.getUser() != null && order.getUser().getId() != null)
                            ? reviewedByUser.getOrDefault(order.getUser().getId(), Collections.emptySet())
                            : Collections.emptySet();
                    return orderMapper.toOrderDto(order, reviewedIds, true);
                })
                .toList();
    }

    @Transactional
    public OrderDtos.OrderResponseDto updateAdminOrderStatus(String idOrCode,
            OrderDtos.UpdateOrderStatusRequest request) {
        Order order = resolveOrder(idOrCode);
        OrderStatus targetStatus;
        try {
            targetStatus = OrderStatus.valueOf(request.getStatus().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID);
        }
        order.transitionTo(targetStatus, request.getReason());
        return persistStateChangeAndNotify(order, true);
    }

    private OrderDtos.OrderResponseDto persistStateChangeAndNotify(Order order) {
        return persistStateChangeAndNotify(order, false);
    }

    private OrderDtos.OrderResponseDto persistStateChangeAndNotify(Order order, boolean includeAdminPayload) {
        if (order.getStatus() == OrderStatus.CANCELLED
                && order.getVoucherCode() != null && !order.getVoucherCode().isBlank()) {
            voucherRepository.findByCodeIgnoreCaseForUpdate(order.getVoucherCode().trim())
                    .ifPresent(voucher -> {
                        voucher.restoreUsage();
                        voucherRepository.save(voucher);
                    });
        }
        Order saved = orderRepository.save(order);
        // Observer Pattern via Spring ApplicationEventPublisher
        try {
            eventPublisher.publishEvent(new OrderStatusChangedEvent(saved, saved.getStatus()));
        } catch (Exception ignored) {
            // Keep order state transition resilient even if a downstream observer fails
        }
        return mapSingleOrder(saved, includeAdminPayload);
    }

    public Order resolveOrder(String idOrCode) {
        if (idOrCode == null || idOrCode.isBlank()) {
            throw new BusinessException(ErrorCode.ORDER_CODE_EMPTY);
        }
        String trimmed = idOrCode.trim();
        return orderRepository.findByOrderCodeIgnoreCase(trimmed)
                .orElseGet(() -> {
                    try {
                        Long id = Long.parseLong(trimmed);
                        return orderRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ORDER_NOT_FOUND));
                    } catch (NumberFormatException ex) {
                        throw new ResourceNotFoundException(ErrorCode.ORDER_NOT_FOUND);
                    }
                });
    }

    public OrderDtos.OrderResponseDto toOrderDto(Order order) {
        return mapSingleOrder(order);
    }

    private OrderDtos.OrderResponseDto mapSingleOrder(Order order) {
        return mapSingleOrder(order, false);
    }

    private OrderDtos.OrderResponseDto mapSingleOrder(Order order, boolean includeAdminPayload) {
        Set<Long> reviewedProductIds = (order.getUser() != null && order.getUser().getId() != null)
                ? new HashSet<>(reviewRepository.findReviewedProductIdsByUserId(order.getUser().getId()))
                : Collections.emptySet();
        return orderMapper.toOrderDto(order, reviewedProductIds, includeAdminPayload);
    }

    private void saveShippingAddressToUserBookIfNotExists(User user, String recipientName, String phone,
            String shippingAddress) {
        try {
            if (user.syncShippingAddressIfAbsent(recipientName, phone, shippingAddress)) {
                userRepository.save(user);
            }
        } catch (Exception ignored) {
        }
    }
}
