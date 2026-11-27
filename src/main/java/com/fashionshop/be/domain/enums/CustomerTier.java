package com.fashionshop.be.domain.enums;

import lombok.Getter;

import java.math.BigDecimal;

/**
 * Domain Policy Enum (GRASP Information Expert):
 * Encapsulates customer membership tier classification thresholds based on cumulative spending.
 */
@Getter
public enum CustomerTier {
    DIAMOND("Kim cương", new BigDecimal("5000000")),
    GOLD("Vàng", new BigDecimal("2000000")),
    MEMBER("Thành viên", BigDecimal.ZERO);

    private final String displayName;
    private final BigDecimal minSpentThreshold;

    CustomerTier(String displayName, BigDecimal minSpentThreshold) {
        this.displayName = displayName;
        this.minSpentThreshold = minSpentThreshold;
    }

    public static CustomerTier fromTotalSpent(BigDecimal totalSpent) {
        BigDecimal effective = totalSpent == null ? BigDecimal.ZERO : totalSpent;
        for (CustomerTier tier : values()) {
            if (effective.compareTo(tier.minSpentThreshold) >= 0) {
                return tier;
            }
        }
        return MEMBER;
    }
}
