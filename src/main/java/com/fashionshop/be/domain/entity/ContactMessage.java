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
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "contact_messages")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContactMessage extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContactStatus status = ContactStatus.NEW;

    @Setter(AccessLevel.NONE)
    @Column(name = "admin_reply", columnDefinition = "TEXT")
    private String adminReply;

    @Setter(AccessLevel.NONE)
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
