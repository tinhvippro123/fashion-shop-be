package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends BaseEntity {

    @Column(name = "order_code", nullable = false, unique = true, length = 50)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "recipient_name", nullable = false, length = 150)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false, length = 25)
    private String recipientPhone;

    @Column(name = "recipient_email", length = 180)
    private String recipientEmail;

    @Column(name = "shipping_address", nullable = false, columnDefinition = "TEXT")
    private String shippingAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod = PaymentMethod.COD;

    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Setter(AccessLevel.NONE)
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Setter(AccessLevel.NONE)
    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Setter(AccessLevel.NONE)
    @Column(name = "shipping_fee", nullable = false, precision = 14, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Setter(AccessLevel.NONE)
    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @Setter(AccessLevel.NONE)
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "shipping_at")
    private LocalDateTime shippingAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrderItem> items = new ArrayList<>();

    @Builder
    private Order(
            String orderCode,
            User user,
            String recipientName,
            String recipientPhone,
            String recipientEmail,
            String shippingAddress,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingFee,
            BigDecimal totalAmount,
            String voucherCode,
            OrderStatus status,
            String note
    ) {
        validateNonNegativeAmount(subtotal);
        validateNonNegativeAmount(discountAmount);
        validateNonNegativeAmount(shippingFee);
        validateNonNegativeAmount(totalAmount);

        this.orderCode = orderCode;
        this.user = user;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.recipientEmail = recipientEmail;
        this.shippingAddress = shippingAddress;
        this.paymentMethod = paymentMethod != null ? paymentMethod : PaymentMethod.COD;
        this.paymentStatus = paymentStatus != null ? paymentStatus : PaymentStatus.UNPAID;
        this.subtotal = subtotal != null ? subtotal : BigDecimal.ZERO;
        this.discountAmount = discountAmount != null ? discountAmount : BigDecimal.ZERO;
        this.shippingFee = shippingFee != null ? shippingFee : BigDecimal.ZERO;
        this.totalAmount = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        this.voucherCode = voucherCode;
        this.status = status != null ? status : OrderStatus.PENDING;
        this.note = note;
        this.items = new ArrayList<>();
    }

    private static void validateNonNegativeAmount(BigDecimal amount) {
        if (amount != null && amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRICE);
        }
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(this.items);
    }

    public void addItem(OrderItem item) {
        item.assignToOrder(this);
        this.items.add(item);
    }

    public void recalculateTotals(BigDecimal shipping, BigDecimal discount) {
        this.subtotal = this.items.stream()
                .map(OrderItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        this.shippingFee = shipping == null ? BigDecimal.ZERO : shipping.max(BigDecimal.ZERO);
        this.discountAmount = discount == null ? BigDecimal.ZERO : discount.max(BigDecimal.ZERO);

        BigDecimal rawTotal = this.subtotal.add(this.shippingFee).subtract(this.discountAmount);
        this.totalAmount = rawTotal.max(BigDecimal.ZERO);
    }

    public void confirmOnlinePayment() {
        this.paymentStatus = PaymentStatus.PAID;
        if (this.status == OrderStatus.PENDING) {
            transitionTo(OrderStatus.PROCESSING, null);
        }
    }

    public void transitionTo(OrderStatus nextStatus, String reason) {
        if (!this.status.canTransitionTo(nextStatus)) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID);
        }
        this.status = nextStatus;
        nextStatus.applyEntryEffects(createTransitionTarget(), LocalDateTime.now(), reason);
    }

    private OrderStatus.StateTransitionTarget createTransitionTarget() {
        return new OrderStatus.StateTransitionTarget() {
            @Override
            public void onEnterProcessing(LocalDateTime now) {
                enterProcessing(now);
            }

            @Override
            public void onEnterShipping(LocalDateTime now) {
                enterShipping(now);
            }

            @Override
            public void onEnterCompleted(LocalDateTime now) {
                enterCompleted(now);
            }

            @Override
            public void onEnterCancelled(LocalDateTime now, String reason) {
                enterCancelled(now, reason);
            }
        };
    }

    private void enterProcessing(LocalDateTime now) {
        if (this.confirmedAt == null) {
            this.confirmedAt = now;
        }
        if (this.paymentMethod != null && this.paymentMethod.isOnlinePrepaid()) {
            this.paymentStatus = PaymentStatus.PAID;
        }
    }

    private void enterShipping(LocalDateTime now) {
        if (this.confirmedAt == null) {
            this.confirmedAt = this.getCreatedAt() != null ? this.getCreatedAt() : now;
        }
        if (this.shippingAt == null) {
            this.shippingAt = now;
        }
    }

    private void enterCompleted(LocalDateTime now) {
        if (this.confirmedAt == null) {
            this.confirmedAt = this.getCreatedAt() != null ? this.getCreatedAt() : now;
        }
        if (this.shippingAt == null) {
            this.shippingAt = now;
        }
        if (this.completedAt == null) {
            this.completedAt = now;
        }
        this.paymentStatus = PaymentStatus.PAID;
    }

    private void enterCancelled(LocalDateTime now, String reason) {
        if (this.cancelledAt == null) {
            this.cancelledAt = now;
        }
        this.cancelReason = (reason == null || reason.isBlank()) ? "Hủy đơn hàng" : reason;
        if (this.paymentStatus == PaymentStatus.PAID) {
            this.paymentStatus = PaymentStatus.REFUNDED;
        }
    }
}
