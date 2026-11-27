package com.fashionshop.be.domain.enums;

import com.fashionshop.be.domain.entity.Order;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Idiomatic Java State Pattern via polymorphic Enum constants:
 * Each state encapsulates both its legal outgoing transitions and its entry side-effects on Order,
 * eliminating repetitive switch/if-else blocks in Order.transitionTo().
 */
public enum OrderStatus {
    PENDING {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(PROCESSING, CANCELLED);
        }

        @Override
        public void applyEntryEffects(Order order, LocalDateTime now, String reason) {
            // Initial state — no entry timestamp mutation required
        }
    },
    PROCESSING {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(SHIPPING, CANCELLED);
        }

        @Override
        public void applyEntryEffects(Order order, LocalDateTime now, String reason) {
            order.applyProcessingEntry(now);
        }
    },
    SHIPPING {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.of(COMPLETED, CANCELLED);
        }

        @Override
        public void applyEntryEffects(Order order, LocalDateTime now, String reason) {
            order.applyShippingEntry(now);
        }
    },
    COMPLETED {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.noneOf(OrderStatus.class);
        }

        @Override
        public void applyEntryEffects(Order order, LocalDateTime now, String reason) {
            order.applyCompletedEntry(now);
        }
    },
    CANCELLED {
        @Override
        public Set<OrderStatus> allowedNextStatuses() {
            return EnumSet.noneOf(OrderStatus.class);
        }

        @Override
        public void applyEntryEffects(Order order, LocalDateTime now, String reason) {
            order.applyCancelledEntry(now, reason);
        }
    };

    public boolean canTransitionTo(OrderStatus target) {
        return target != null && this != target && allowedNextStatuses().contains(target);
    }

    public abstract Set<OrderStatus> allowedNextStatuses();

    public abstract void applyEntryEffects(Order order, LocalDateTime now, String reason);
}
