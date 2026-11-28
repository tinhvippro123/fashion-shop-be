package com.fashionshop.be;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
public class NotificationIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private com.fashionshop.be.service.PaymentService paymentService;

    @Autowired
    private com.fashionshop.be.config.VnPayConfig vnPayConfig;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    @Test
    void testOrderNotificationLifecycleViaApplicationEventPublisher() {
        // 1. Create customer user
        String email = "notif_user_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
        User user = userRepository.save(User.builder()
                .email(email)
                .passwordHash("password123")
                .fullName("Test Customer")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        // 2. Create order for customer
        String orderCode = "ORD-TEST-" + System.currentTimeMillis();
        Order order = orderRepository.save(Order.builder()
                .orderCode(orderCode)
                .user(user)
                .status(OrderStatus.PENDING)
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.UNPAID)
                .recipientName("Test Customer")
                .recipientPhone("0987654321")
                .recipientEmail(email)
                .shippingAddress("123 Test Street, Hanoi")
                .subtotal(new BigDecimal("500000"))
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("530000"))
                .build());

        long initialUnread = notificationService.getUnreadCount(user);
        assertEquals(0, initialUnread);

        // 3. Publish Spring domain events (Observer Pattern) for PROCESSING -> SHIPPING -> COMPLETED
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order, OrderStatus.PROCESSING));
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order, OrderStatus.SHIPPING));
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order, OrderStatus.COMPLETED));

        long unreadCount = notificationService.getUnreadCount(user);
        assertEquals(3, unreadCount);

        var recentList = notificationService.getRecentNotifications(user, 10);
        assertEquals(3, recentList.size());
        assertTrue(recentList.stream().anyMatch(n -> n.getTitle().contains("đã giao thành công")));

        // 4. Mark all as read
        notificationService.markAllAsRead(user);
        assertEquals(0, notificationService.getUnreadCount(user));
    }

    @Test
    void onlinePaymentConfirmationShouldPublishOrderStatusChangedEventToObservers() {
        String email = "vnpay_observer_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
        User user = userRepository.save(User.builder()
                .email(email)
                .passwordHash("password123")
                .fullName("VNPay Customer")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        String orderCode = "ORD-VNP-" + System.currentTimeMillis();
        orderRepository.save(Order.builder()
                .orderCode(orderCode)
                .user(user)
                .status(OrderStatus.PENDING)
                .paymentMethod(PaymentMethod.VNPAY)
                .paymentStatus(PaymentStatus.UNPAID)
                .recipientName("VNPay Customer")
                .recipientPhone("0987654321")
                .recipientEmail(email)
                .shippingAddress("123 Nguyễn Huệ, TP.HCM")
                .subtotal(new BigDecimal("800000"))
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("830000"))
                .build());

        assertEquals(0, notificationService.getUnreadCount(user));

        // Confirming online payment transitions PENDING -> PROCESSING and must notify observers
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
        );
        try {
            paymentService.markDirectPaymentSuccess(orderCode, "NCB", null);
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertEquals(1, notificationService.getUnreadCount(user));
        var recent = notificationService.getRecentNotifications(user, 5);
        assertTrue(recent.stream().anyMatch(n -> orderCode.equals(n.getOrderCode())));
    }

    @Test
    void markSingleNotificationAsReadShouldDelegateToDomainEntityAndEnforceOwnership() {
        User owner = userRepository.save(User.builder()
                .email("notif_single_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .passwordHash("password123")
                .fullName("Owner User")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());
        User stranger = userRepository.save(User.builder()
                .email("notif_stranger_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .passwordHash("password123")
                .fullName("Stranger User")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        Order order = orderRepository.save(Order.builder()
                .orderCode("ORD-SINGLE-" + System.currentTimeMillis())
                .user(owner)
                .status(OrderStatus.PENDING)
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.UNPAID)
                .recipientName("Owner User")
                .recipientPhone("0911222333")
                .recipientEmail(owner.getEmail())
                .shippingAddress("123 Lê Lợi")
                .subtotal(new BigDecimal("400000"))
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("430000"))
                .build());

        eventPublisher.publishEvent(new OrderStatusChangedEvent(order, OrderStatus.PROCESSING));
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order, OrderStatus.SHIPPING));
        assertEquals(2, notificationService.getUnreadCount(owner));

        var list = notificationService.getRecentNotifications(owner, 10);
        Long targetId = list.get(0).getId();

        assertThrows(com.fashionshop.be.exception.ForbiddenException.class,
                () -> notificationService.markAsRead(stranger, targetId));

        var updatedDto = notificationService.markAsRead(owner, targetId);
        assertTrue(updatedDto.isRead());
        assertNotNull(updatedDto.getReadAt());
        assertEquals(1, notificationService.getUnreadCount(owner));
    }

    @Test
    void vnPaySignedCallbackShouldRejectMismatchedAmountAndConfirmExactAmount() {
        User user = userRepository.save(User.builder()
                .email("vnpay_amt_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .passwordHash("password123")
                .fullName("VNPay Callback Buyer")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        String orderCode = "ORD-CB-" + System.currentTimeMillis();
        orderRepository.save(Order.builder()
                .orderCode(orderCode)
                .user(user)
                .status(OrderStatus.PENDING)
                .paymentMethod(PaymentMethod.VNPAY)
                .paymentStatus(PaymentStatus.UNPAID)
                .recipientName("VNPay Callback Buyer")
                .recipientPhone("0987654321")
                .recipientEmail(user.getEmail())
                .shippingAddress("68 Đồng Khởi, TP.HCM")
                .subtotal(new BigDecimal("700000"))
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("730000"))
                .build());

        java.util.Map<String, String> tamperedFields = new java.util.HashMap<>();
        tamperedFields.put("vnp_TxnRef", orderCode);
        tamperedFields.put("vnp_Amount", "50000000"); // 500,000 VND != 730,000 VND
        tamperedFields.put("vnp_ResponseCode", "00");
        tamperedFields.put("vnp_TransactionNo", "14000001");
        tamperedFields.put("vnp_BankCode", "NCB");
        tamperedFields.put("vnp_PayDate", "20261128193000");
        String tamperedHash = vnPayConfig.hashAllFields(tamperedFields);
        tamperedFields.put("vnp_SecureHash", tamperedHash);

        var mismatchEx = assertThrows(com.fashionshop.be.exception.BusinessException.class,
                () -> paymentService.verifyVnPayCallback(tamperedFields));
        assertEquals(com.fashionshop.be.exception.ErrorCode.PAYMENT_AMOUNT_MISMATCH, mismatchEx.getErrorCode());

        java.util.Map<String, String> validFields = new java.util.HashMap<>();
        validFields.put("vnp_TxnRef", orderCode);
        validFields.put("vnp_Amount", "73000000"); // 730,000 VND * 100
        validFields.put("vnp_ResponseCode", "00");
        validFields.put("vnp_TransactionNo", "14000002");
        validFields.put("vnp_BankCode", "NCB");
        validFields.put("vnp_PayDate", "20261128193100");
        validFields.put("vnp_SecureHash", vnPayConfig.hashAllFields(validFields));

        var result = paymentService.verifyVnPayCallback(validFields);
        assertTrue(result.isSuccess());
        Order updatedOrder = orderRepository.findByOrderCodeIgnoreCase(orderCode).orElseThrow();
        assertEquals(PaymentStatus.PAID, updatedOrder.getPaymentStatus());
        assertEquals(OrderStatus.PROCESSING, updatedOrder.getStatus());
        assertEquals(1, notificationService.getUnreadCount(user));
    }

    @Test
    void rolledBackOrderAndObserverFailureMustRespectAfterCommitAndRequiresNewIsolation() {
        User user = userRepository.save(User.builder()
                .email("notif_iso_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .passwordHash("password123")
                .fullName("Isolation User")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        String orderCode = "ORD-ISO-" + System.currentTimeMillis();
        Order order = orderRepository.save(Order.builder()
                .orderCode(orderCode)
                .user(user)
                .status(OrderStatus.PENDING)
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.UNPAID)
                .recipientName("Isolation User")
                .recipientPhone("0987654321")
                .recipientEmail(user.getEmail())
                .shippingAddress("10 Lý Tự Trọng, TP.HCM")
                .subtotal(new BigDecimal("500000"))
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("530000"))
                .build());

        // 1. If the order transaction rolls back AFTER publishing OrderStatusChangedEvent,
        // AFTER_COMMIT must prevent creating a phantom notification
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(new OrderStatusChangedEvent(order, OrderStatus.PROCESSING));
            status.setRollbackOnly();
        });
        assertEquals(0, notificationService.getUnreadCount(user),
                "Rolled-back order transaction must not emit phantom notifications");

        // 2. If a downstream notification observer encounters an invalid/transient user payload,
        // REQUIRES_NEW + AFTER_COMMIT must never mark the committed Order transaction as rollback-only
        User transientUser = User.builder()
                .email("unsaved_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com")
                .passwordHash("h")
                .fullName("Transient")
                .build();
        Order brokenEventPayload = Order.builder()
                .orderCode("ORD-BROKEN-OBS")
                .user(transientUser)
                .recipientName("Transient")
                .recipientPhone("0900000000")
                .shippingAddress("HCM")
                .build();

        transactionTemplate.executeWithoutResult(status -> {
            Order managedOrder = orderRepository.findByOrderCodeIgnoreCase(orderCode).orElseThrow();
            managedOrder.transitionTo(OrderStatus.PROCESSING, null);
            orderRepository.save(managedOrder);
            try {
                eventPublisher.publishEvent(new OrderStatusChangedEvent(brokenEventPayload, OrderStatus.PROCESSING));
            } catch (Exception ignored) {
            }
        });

        Order committedOrder = orderRepository.findByOrderCodeIgnoreCase(orderCode).orElseThrow();
        assertEquals(OrderStatus.PROCESSING, committedOrder.getStatus(),
                "Committed order state transition must survive downstream notification observer failure");
    }
}
