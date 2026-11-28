package com.fashionshop.be.domain.enums;

import lombok.Getter;

/**
 * Domain Policy Enum (GRASP Information Expert & OCP):
 * Encapsulates localized campaign phase display label without external switch-cases.
 */
@Getter
public enum VoucherPhase {
    CANCELLED("Đã hủy"),
    ENDED("Đã kết thúc"),
    UPCOMING("Sắp diễn ra"),
    RUNNING("Đang diễn ra");

    private final String displayName;

    VoucherPhase(String displayName) {
        this.displayName = displayName;
    }
}
