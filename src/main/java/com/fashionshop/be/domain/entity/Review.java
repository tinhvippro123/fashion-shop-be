package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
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

@Entity
@Table(name = "reviews")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private int rating;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Setter(AccessLevel.NONE)
    @Column(name = "admin_reply", columnDefinition = "TEXT")
    private String adminReply;

    @Setter(AccessLevel.NONE)
    @Column(name = "is_visible", nullable = false)
    private boolean isVisible = true;

    @Builder
    private Review(
            User user,
            Product product,
            int rating,
            String comment,
            String adminReply,
            Boolean isVisible
    ) {
        if (rating < 1 || rating > 5) {
            throw new BusinessException(ErrorCode.REVIEW_RATING_INVALID);
        }
        this.user = user;
        this.product = product;
        this.rating = rating;
        this.comment = comment;
        this.adminReply = adminReply;
        this.isVisible = isVisible == null || isVisible;
    }

    public void reply(String replyContent) {
        if (replyContent == null || replyContent.isBlank()) {
            throw new BusinessException(ErrorCode.REVIEW_REPLY_EMPTY);
        }
        this.adminReply = replyContent.trim();
    }

    public void toggleVisibility() {
        this.isVisible = !this.isVisible;
    }
}
