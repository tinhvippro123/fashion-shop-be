package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Notification;
import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.dto.NotificationDtos;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ForbiddenException;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.exception.UnauthorizedException;
import com.fashionshop.be.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @EventListener
    @Transactional
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        if (event == null) {
            return;
        }
        createOrderNotification(event.order(), event.newStatus());
    }

    @Transactional
    public void createOrderNotification(Order order, OrderStatus newStatus) {
        if (order == null || order.getUser() == null) {
            return;
        }

        String orderCode = order.getOrderCode() != null ? order.getOrderCode() : ("#" + order.getId());
        OrderStatus effectiveStatus = newStatus != null ? newStatus : OrderStatus.PENDING;
        String title = OrderNotificationTemplates.title(effectiveStatus, orderCode);
        String message = OrderNotificationTemplates.message(effectiveStatus, orderCode);

        Notification notification = Notification.builder()
                .user(order.getUser())
                .title(title)
                .message(message)
                .type("ORDER_STATUS")
                .orderCode(orderCode)
                .isRead(false)
                .build();

        notificationRepository.save(notification);
        log.info("[NOTIFICATION] Created order notification for user {} on order {}: {}", order.getUser().getEmail(), orderCode, title);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(User user) {
        if (user == null || user.getId() == null) return 0;
        return notificationRepository.countByUserIdAndIsReadFalse(user.getId());
    }

    @Transactional(readOnly = true)
    public List<NotificationDtos.NotificationResponseDto> getRecentNotifications(User user, int limit) {
        if (user == null || user.getId() == null) return List.of();
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), PageRequest.of(0, limit))
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public NotificationDtos.NotificationResponseDto markAsRead(User user, Long notificationId) {
        if (user == null || user.getId() == null) {
            throw new UnauthorizedException(ErrorCode.UNAUTHENTICATED);
        }
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.INVALID_KEY));
        if (notification.getUser() == null || !user.getId().equals(notification.getUser().getId())) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN);
        }
        notification.markAsRead();
        return toDto(notificationRepository.save(notification));
    }

    @Transactional
    public void markAllAsRead(User user) {
        if (user == null || user.getId() == null) return;
        notificationRepository.markAllAsReadByUserId(user.getId(), LocalDateTime.now());
    }

    private NotificationDtos.NotificationResponseDto toDto(Notification n) {
        return NotificationDtos.NotificationResponseDto.builder()
                .id(n.getId())
                .title(n.getTitle())
                .message(n.getMessage())
                .type(n.getType())
                .orderCode(n.getOrderCode())
                .isRead(n.isRead())
                .createdAt(n.getCreatedAt())
                .readAt(n.getReadAt())
                .build();
    }
}
