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

@Entity
@Table(name = "reviews")
@Getter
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

    @Column(name = "admin_reply", columnDefinition = "TEXT")
    private String adminReply;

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
        validateRating(rating);
        this.user = user;
        this.product = product;
        this.rating = rating;
        this.comment = comment;
        this.adminReply = adminReply;
        this.isVisible = isVisible == null || isVisible;
    }

    private static void validateRating(int rating) {
        if (rating < 1 || rating > 5) {
            throw new BusinessException(ErrorCode.REVIEW_RATING_INVALID);
        }
    }

    public void updateContent(int newRating, String newComment) {
        validateRating(newRating);
        this.rating = newRating;
        this.comment = newComment == null ? null : newComment.trim();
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
