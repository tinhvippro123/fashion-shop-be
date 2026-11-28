package com.fashionshop.be.mapper;

import com.fashionshop.be.domain.entity.Notification;
import com.fashionshop.be.dto.NotificationDtos;
import org.springframework.stereotype.Component;

/**
 * Pure Single Responsibility Mapper:
 * Converts Notification domain entities into NotificationResponseDto with zero Repository dependencies.
 */
@Component
public class NotificationMapper {

    public NotificationDtos.NotificationResponseDto toDto(Notification n) {
        if (n == null) {
            return null;
        }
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
