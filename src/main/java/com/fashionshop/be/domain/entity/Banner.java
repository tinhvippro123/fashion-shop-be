package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.BannerPosition;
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

@Entity
@Table(name = "banners")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Banner extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 255)
    private String subtitle;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "target_url", length = 500)
    private String targetUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BannerPosition position;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Builder
    private Banner(
            String title,
            String subtitle,
            String imageUrl,
            String targetUrl,
            BannerPosition position,
            Integer sortOrder,
            Boolean isActive
    ) {
        if (title == null || title.isBlank() || imageUrl == null || imageUrl.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.title = title.trim();
        this.subtitle = subtitle != null ? subtitle.trim() : null;
        this.imageUrl = imageUrl.trim();
        this.targetUrl = targetUrl != null ? targetUrl.trim() : null;
        this.position = position;
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.isActive = isActive == null || isActive;
    }

    public void updateDetails(
            String newTitle,
            String newSubtitle,
            String newImageUrl,
            String newTargetUrl,
            BannerPosition newPosition,
            Integer newSortOrder,
            Boolean active
    ) {
        if (newTitle != null && !newTitle.isBlank()) {
            this.title = newTitle.trim();
        }
        if (newSubtitle != null) {
            this.subtitle = newSubtitle.trim();
        }
        if (newImageUrl != null && !newImageUrl.isBlank()) {
            this.imageUrl = newImageUrl.trim();
        }
        if (newTargetUrl != null) {
            this.targetUrl = newTargetUrl.trim();
        }
        if (newPosition != null) {
            this.position = newPosition;
        }
        if (newSortOrder != null) {
            this.sortOrder = newSortOrder;
        }
        if (active != null) {
            this.isActive = active;
        }
    }

    public void toggleActive() {
        this.isActive = !this.isActive;
    }
}

