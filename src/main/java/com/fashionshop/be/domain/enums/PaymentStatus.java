package com.fashionshop.be.domain.enums;

/**
 * Domain Policy Enum (GRASP Information Expert & Polymorphism):
 * Encapsulates localized payment status display label per payment method.
 */
public enum PaymentStatus {
    UNPAID {
        @Override
        public String formatLabel(PaymentMethod method) {
            return "Chưa thanh toán (" + resolveMethodName(method) + ")";
        }
    },
    PAID {
        @Override
        public String formatLabel(PaymentMethod method) {
            return "Đã thanh toán (" + resolveMethodName(method) + ")";
        }
    },
    REFUNDED {
        @Override
        public String formatLabel(PaymentMethod method) {
            return "Đã hoàn tiền";
        }
    };

    private static String resolveMethodName(PaymentMethod method) {
        return (method != null ? method : PaymentMethod.COD).getDisplayName();
    }

    public abstract String formatLabel(PaymentMethod method);
}

