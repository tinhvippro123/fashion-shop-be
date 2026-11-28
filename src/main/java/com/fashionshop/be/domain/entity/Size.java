package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Locale;

@Entity
@Table(name = "sizes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Size extends BaseEntity {

    @Column(nullable = false, unique = true, length = 30)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    @Builder
    private Size(String name, Integer sortOrder) {
        validateName(name);
        this.name = name.trim().toUpperCase(Locale.ROOT);
        this.sortOrder = sortOrder == null ? 0 : sortOrder;
    }

    private static void validateName(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            throw new BusinessException(ErrorCode.SIZE_NAME_EMPTY);
        }
    }

    public void updateDetails(String newName, Integer newSortOrder) {
        if (newName != null && !newName.isBlank()) {
            this.name = newName.trim().toUpperCase(Locale.ROOT);
        }
        if (newSortOrder != null && newSortOrder > 0) {
            this.sortOrder = newSortOrder;
        }
    }
}

