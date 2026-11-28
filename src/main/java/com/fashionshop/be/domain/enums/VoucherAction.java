package com.fashionshop.be.domain.enums;

import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;

import java.util.Locale;

/**
 * Polymorphic Enum Command (OOP Polymorphism & SOLID OCP):
 * Replaces procedural string switch-cases in AdminVoucherService with self-dispatching enum behaviors.
 */
public enum VoucherAction {
    START_NOW {
        @Override
        public void applyTo(Voucher voucher) {
            voucher.startNow();
        }
    },
    END_EARLY {
        @Override
        public void applyTo(Voucher voucher) {
            voucher.endEarly();
        }
    },
    CANCEL {
        @Override
        public void applyTo(Voucher voucher) {
            voucher.cancel();
        }
    };

    public abstract void applyTo(Voucher voucher);

    public static VoucherAction fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_KEY);
        }
        try {
            return VoucherAction.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.INVALID_KEY);
        }
    }
}
