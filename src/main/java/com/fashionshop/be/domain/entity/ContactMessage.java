package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.ContactStatus;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "contact_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ContactStatus status = ContactStatus.NEW;

    @Column(name = "admin_reply", columnDefinition = "TEXT")
    private String adminReply;

    @Column(name = "replied_at")
    private LocalDateTime repliedAt;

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
