package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ForbiddenException;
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

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends BaseEntity {

    private static final SecureRandom ORDER_CODE_RANDOM = new SecureRandom();
    private static final String ORDER_CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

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

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "shipping_fee", nullable = false, precision = 14, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "shipping_at")
    private LocalDateTime shippingAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Getter(AccessLevel.NONE)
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

    public static String generateOrderCode(LocalDateTime timestamp) {
        LocalDateTime effective = timestamp != null ? timestamp : LocalDateTime.now();
        StringBuilder suffix = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            suffix.append(ORDER_CODE_CHARS.charAt(ORDER_CODE_RANDOM.nextInt(ORDER_CODE_CHARS.length())));
        }
        return "ORD-" + effective.format(DateTimeFormatter.ofPattern("yyMMdd")) + "-" + suffix;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(this.items);
    }

    public void addItem(OrderItem item) {
        item.assignToOrder(this);
        this.items.add(item);
    }

    public void applyVoucherCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(ErrorCode.VOUCHER_NOT_FOUND);
        }
        this.voucherCode = code.trim();
    }

    public void attachCustomerIfAbsent(User customer) {
        if (this.user == null && customer != null) {
            this.user = customer;
        }
    }

    public void verifyTrackingPhone(String candidatePhone) {
        if (candidatePhone == null || candidatePhone.isBlank()) {
            throw new BusinessException(ErrorCode.ORDER_PHONE_EMPTY);
        }
        if (this.recipientPhone == null || !this.recipientPhone.equals(candidatePhone.trim())) {
            throw new BusinessException(ErrorCode.ORDER_PHONE_MISMATCH);
        }
    }

    private void ensureOwnedBy(User requester) {
        if (this.user == null || requester == null || this.user.getId() == null
                || !this.user.getId().equals(requester.getId())) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN);
        }
    }

    public void cancelByCustomer(User customer, String reason) {
        ensureOwnedBy(customer);
        if (this.status != OrderStatus.PENDING) {
            throw new BusinessException(ErrorCode.CANNOT_CANCEL_ORDER);
        }
        String resolvedReason = (reason == null || reason.isBlank())
                ? "Khách hàng yêu cầu hủy đơn"
                : reason.trim();
        transitionTo(OrderStatus.CANCELLED, resolvedReason);
    }

    public void cancelUnpaidCheckout(User requester, String reason) {
        ensureOwnedBy(requester);
        if (this.status != OrderStatus.PENDING || this.paymentStatus == PaymentStatus.PAID) {
            throw new BusinessException(ErrorCode.CANNOT_CANCEL_ORDER);
        }
        String resolvedReason = (reason == null || reason.isBlank())
                ? "Khách hàng hủy thanh toán hoặc thay đổi đơn hàng"
                : reason.trim();
        transitionTo(OrderStatus.CANCELLED, resolvedReason);
    }

    public void ensurePayableBy(User requester, String candidatePhone) {
        if (this.user != null) {
            ensureOwnedBy(requester);
        } else {
            verifyTrackingPhone(candidatePhone);
        }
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
        confirmOnlinePayment(this.totalAmount);
    }

    public void confirmOnlinePayment(BigDecimal paidAmount) {
        if (this.paymentMethod == null || !this.paymentMethod.isOnlinePrepaid()) {
            throw new BusinessException(ErrorCode.PAYMENT_INVALID);
        }
        if (this.status == OrderStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID);
        }
        BigDecimal expectedTotal = this.totalAmount != null ? this.totalAmount : BigDecimal.ZERO;
        if (paidAmount == null || paidAmount.compareTo(expectedTotal) != 0) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        if (this.paymentStatus == PaymentStatus.PAID) {
            return;
        }
        this.paymentStatus = PaymentStatus.PAID;
        if (this.status == OrderStatus.PENDING) {
            transitionTo(OrderStatus.PROCESSING, null);
        }
    }

    public LocalDateTime resolveConfirmedAt() {
        if (this.confirmedAt != null) {
            return this.confirmedAt;
        }
        if (this.status == OrderStatus.PROCESSING
                || this.status == OrderStatus.SHIPPING
                || this.status == OrderStatus.COMPLETED) {
            return (this.status == OrderStatus.PROCESSING && getUpdatedAt() != null)
                    ? getUpdatedAt()
                    : getCreatedAt();
        }
        return null;
    }

    public LocalDateTime resolveShippingAt() {
        if (this.shippingAt != null) {
            return this.shippingAt;
        }
        if (this.status == OrderStatus.SHIPPING || this.status == OrderStatus.COMPLETED) {
            return getUpdatedAt() != null ? getUpdatedAt() : getCreatedAt();
        }
        return null;
    }

    public LocalDateTime resolveCompletedAt() {
        if (this.completedAt != null) {
            return this.completedAt;
        }
        if (this.status == OrderStatus.COMPLETED) {
            return getUpdatedAt() != null ? getUpdatedAt() : getCreatedAt();
        }
        return null;
    }

    public LocalDateTime resolveCancelledAt() {
        if (this.cancelledAt != null) {
            return this.cancelledAt;
        }
        if (this.status == OrderStatus.CANCELLED) {
            return getUpdatedAt() != null ? getUpdatedAt() : getCreatedAt();
        }
        return null;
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
        this.items.forEach(OrderItem::releaseReservedStock);
    }
}
