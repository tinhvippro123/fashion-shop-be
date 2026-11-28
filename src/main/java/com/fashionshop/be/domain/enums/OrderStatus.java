package com.fashionshop.be.domain.enums;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Idiomatic Java State Pattern via polymorphic Enum constants:
 * Each state encapsulates both its legal outgoing transitions and its entry side-effects
 * through a capability target instantiated privately inside Order.transitionTo().
 */
public enum OrderStatus {
    PENDING {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(PROCESSING, CANCELLED);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            // Initial state — no entry timestamp mutation required
        }

        @Override
        public String formatNotificationTitle(String orderCode) {
            return "Cập nhật đơn hàng " + orderCode;
        }

        @Override
        public String formatNotificationMessage(String orderCode) {
            return "Đơn hàng " + orderCode + " đã được cập nhật trạng thái mới.";
        }
    },
    PROCESSING {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(SHIPPING, CANCELLED);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterProcessing(now);
        }

        @Override
        public String formatNotificationTitle(String orderCode) {
            return "Đơn hàng đang chuẩn bị";
        }

        @Override
        public String formatNotificationMessage(String orderCode) {
            return "Đơn hàng " + orderCode + " đã được xác nhận và đang được chuẩn bị đóng gói.";
        }
    },
    SHIPPING {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(COMPLETED, CANCELLED);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterShipping(now);
        }

        @Override
        public String formatNotificationTitle(String orderCode) {
            return "Đơn hàng đang được giao";
        }

        @Override
        public String formatNotificationMessage(String orderCode) {
            return "Đơn hàng " + orderCode + " đã được gửi tới đơn vị vận chuyển và đang trên đường giao đến bạn.";
        }
    },
    COMPLETED {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.noneOf(OrderStatus.class);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterCompleted(now);
        }

        @Override
        public String formatNotificationTitle(String orderCode) {
            return "Đơn hàng đã giao thành công";
        }

        @Override
        public String formatNotificationMessage(String orderCode) {
            return "Đơn hàng " + orderCode + " đã được giao hoàn tất. Cảm ơn bạn đã lựa chọn mua sắm tại LUXE Fashion!";
        }
    },
    CANCELLED {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.noneOf(OrderStatus.class);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterCancelled(now, reason);
        }

        @Override
        public String formatNotificationTitle(String orderCode) {
            return "Đơn hàng đã hủy";
        }

        @Override
        public String formatNotificationMessage(String orderCode) {
            return "Đơn hàng " + orderCode + " đã được hủy cập nhật.";
        }
    };

    public interface StateTransitionTarget {
        void onEnterProcessing(LocalDateTime now);

        void onEnterShipping(LocalDateTime now);

        void onEnterCompleted(LocalDateTime now);

        void onEnterCancelled(LocalDateTime now, String reason);
    }

    public boolean canTransitionTo(OrderStatus target) {
        return target != null && this != target && allowedNextStatuses().contains(target);
    }

    public abstract Set<OrderStatus> allowedNextStatuses();

    public abstract void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason);

    public abstract String formatNotificationTitle(String orderCode);

    public abstract String formatNotificationMessage(String orderCode);
}
