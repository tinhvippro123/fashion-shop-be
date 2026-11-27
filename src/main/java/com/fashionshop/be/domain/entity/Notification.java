package com.fashionshop.be.domain.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@AttributeOverride(name = "updatedAt", column = @Column(name = "updated_at"))
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(length = 50)
    private String type;

    @Column(name = "order_code", length = 50)
    private String orderCode;

    @Setter(AccessLevel.NONE)
    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Setter(AccessLevel.NONE)
    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Builder
    private Notification(
            User user,
            String title,
            String message,
            String type,
            String orderCode,
            Boolean isRead
    ) {
        this.user = user;
        this.title = title;
        this.message = message;
        this.type = type;
        this.orderCode = orderCode;
        this.isRead = Boolean.TRUE.equals(isRead);
    }

    public void markAsRead() {
        this.isRead = true;
        this.readAt = LocalDateTime.now();
    }
}
