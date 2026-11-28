package com.fashionshop.be.domain.enums;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;

import java.math.BigDecimal;

/**
 * Polymorphic Enum (OCP & Information Expert):
 * Owns the valid-terms invariant per discount type while DiscountStrategy owns discount calculation.
 * Adding a new discount type requires adding an enum constant and a @Component DiscountStrategy implementation
 * without conditional branching in Voucher or service code.
 */
public enum DiscountType {
    PERCENTAGE {
        @Override
        public void validateTerms(BigDecimal discountValue, BigDecimal maxDiscountAmount) {
            if (discountValue == null || discountValue.compareTo(Limits.MAX_PERCENTAGE) > 0) {
                throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
            }
            if (maxDiscountAmount != null
                    && (maxDiscountAmount.compareTo(Limits.MIN_VND) < 0
                    || maxDiscountAmount.compareTo(Limits.MAX_VND) > 0)) {
                throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
            }
        }
    },
    FIXED_AMOUNT {
        @Override
        public void validateTerms(BigDecimal discountValue, BigDecimal maxDiscountAmount) {
            if (discountValue == null
                    || discountValue.compareTo(Limits.MIN_VND) < 0
                    || discountValue.compareTo(Limits.MAX_VND) > 0) {
                throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
            }
        }
    };

    public abstract void validateTerms(BigDecimal discountValue, BigDecimal maxDiscountAmount);

    private static final class Limits {
        static final BigDecimal MIN_VND = new BigDecimal("1000");
        static final BigDecimal MAX_VND = new BigDecimal("50000000");
        static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100");
    }
}

