package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.ContactStatus;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "contact_messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContactMessage extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 50)
    private String fullName;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(length = 10)
    private String phone;

    @Column(nullable = false, length = 100)
    private String subject;

    @Column(nullable = false, length = 1000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ContactStatus status = ContactStatus.NEW;

    @Column(name = "admin_reply", length = 1000)
    private String adminReply;

    @Column(name = "replied_at")
    private LocalDateTime repliedAt;

    @Builder
    private ContactMessage(
            String fullName,
            String email,
            String phone,
            String subject,
            String message,
            ContactStatus status
    ) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.subject = subject;
        this.message = message;
        this.status = status != null ? status : ContactStatus.NEW;
    }

    /**
     * OOP Encapsulation: Đóng gói quy tắc phản hồi yêu cầu liên hệ và chuyển trạng thái.
     */
    public void reply(String replyContent) {
        if (replyContent == null || replyContent.isBlank()) {
            throw new BusinessException(ErrorCode.CONTACT_REPLY_EMPTY);
        }
        this.adminReply = replyContent.trim();
        this.status = ContactStatus.REPLIED;
        this.repliedAt = LocalDateTime.now();
    }
}
