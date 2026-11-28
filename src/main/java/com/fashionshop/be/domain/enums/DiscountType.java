package com.fashionshop.be.domain.enums;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Polymorphic Enum (OCP & Information Expert):
 * Owns the valid-terms invariant and display benefit formatting per discount type,
 * while DiscountStrategy owns runtime discount calculation.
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

        @Override
        public String formatBenefit(BigDecimal discountValue, BigDecimal maxDiscountAmount) {
            BigDecimal safeValue = discountValue == null ? BigDecimal.ZERO : discountValue;
            String summary = safeValue.stripTrailingZeros().toPlainString() + "%";
            if (maxDiscountAmount != null) {
                return summary + " (Tối đa " + formatCurrencyVnd(maxDiscountAmount) + ")";
            }
            return summary;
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

        @Override
        public String formatBenefit(BigDecimal discountValue, BigDecimal maxDiscountAmount) {
            return formatCurrencyVnd(discountValue);
        }
    };

    public abstract void validateTerms(BigDecimal discountValue, BigDecimal maxDiscountAmount);

    public abstract String formatBenefit(BigDecimal discountValue, BigDecimal maxDiscountAmount);

    private static String formatCurrencyVnd(BigDecimal amount) {
        if (amount == null) {
            return "0 ₫";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", symbols);
        return df.format(amount) + " ₫";
    }

    private static final class Limits {
        static final BigDecimal MIN_VND = new BigDecimal("1000");
        static final BigDecimal MAX_VND = new BigDecimal("50000000");
        static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100");
    }
}

