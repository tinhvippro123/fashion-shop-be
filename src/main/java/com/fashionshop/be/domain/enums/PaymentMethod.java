package com.fashionshop.be.domain.enums;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import lombok.Getter;

import java.util.Locale;

/**
 * Domain Policy Enum (GRASP Information Expert & OCP):
 * Encapsulates display label, online prepayment semantics, and strict input parsing per payment method.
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

    public static PaymentMethod fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return COD;
        }
        try {
            return PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.PAYMENT_INVALID);
        }
    }
}
