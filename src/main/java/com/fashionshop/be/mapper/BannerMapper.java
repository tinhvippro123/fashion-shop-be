package com.fashionshop.be.mapper;

import com.fashionshop.be.domain.entity.Banner;
import com.fashionshop.be.dto.BannerDtos;
import org.springframework.stereotype.Component;

/**
 * Pure Single Responsibility Mapper:
 * Converts Banner domain entities into BannerResponseDto with zero Repository dependencies.
 */
@Component
public class BannerMapper {

    public BannerDtos.BannerResponseDto toDto(Banner banner) {
        if (banner == null) {
            return null;
        }
        return BannerDtos.BannerResponseDto.builder()
                .id(banner.getId())
                .title(banner.getTitle())
                .subtitle(banner.getSubtitle())
                .imageUrl(banner.getImageUrl())
                .targetUrl(banner.getTargetUrl())
                .position(banner.getPosition())
                .sortOrder(banner.getSortOrder())
                .isActive(banner.isActive())
                .createdAt(banner.getCreatedAt())
                .updatedAt(banner.getUpdatedAt())
                .build();
    }
}
