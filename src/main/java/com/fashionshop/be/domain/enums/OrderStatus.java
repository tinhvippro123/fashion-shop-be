package com.fashionshop.be.domain.enums;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Idiomatic Java State Pattern via polymorphic Enum constants:
 * Each state encapsulates its legal outgoing transitions and entry side-effects
 * through a capability target instantiated privately inside Order.transitionTo().
 */
public enum OrderStatus {
    PENDING("pending") {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(PROCESSING, CANCELLED);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            // Initial state — no entry timestamp mutation required
        }
    },
    PROCESSING("pending") {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(SHIPPING, CANCELLED);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterProcessing(now);
        }
    },
    SHIPPING("shipping") {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(COMPLETED, CANCELLED);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterShipping(now);
        }
    },
    COMPLETED("completed") {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.noneOf(OrderStatus.class);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterCompleted(now);
        }
    },
    CANCELLED("cancelled") {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.noneOf(OrderStatus.class);
        }

        @Override
        public void applyEntryEffects(StateTransitionTarget target, LocalDateTime now, String reason) {
            target.onEnterCancelled(now, reason);
        }
    };

    private final String dashboardStatusKey;

    OrderStatus(String dashboardStatusKey) {
        this.dashboardStatusKey = dashboardStatusKey;
    }

    public String getDashboardStatusKey() {
        return this.dashboardStatusKey;
    }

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
}
