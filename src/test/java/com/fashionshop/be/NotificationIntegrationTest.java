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
    private ApplicationEventPublisher eventPublisher;

    @Test
    @Transactional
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
    @Transactional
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
    @Transactional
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
}
