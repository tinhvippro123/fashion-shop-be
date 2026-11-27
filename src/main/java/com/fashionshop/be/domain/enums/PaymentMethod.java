package com.fashionshop.be.domain.enums;

import lombok.Getter;

/**
 * Domain Policy Enum (GRASP Information Expert & OCP):
 * Encapsulates display label and online prepayment semantics per payment method.
 */
@Getter
public enum PaymentMethod {
    COD("COD", false),
    BANK_TRANSFER("Chuyển khoản", true),
    VNPAY("VNPay", true);

    private final String displayName;
    private final boolean onlinePrepaid;

    PaymentMethod(String displayName, boolean onlinePrepaid) {
        this.displayName = displayName;
        this.onlinePrepaid = onlinePrepaid;
    }
}
