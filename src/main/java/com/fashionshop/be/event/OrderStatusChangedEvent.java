package com.fashionshop.be.event;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.OrderStatus;

/**
 * Domain Event published via Spring's built-in ApplicationEventPublisher (Observer Pattern)
 * whenever an Order transitions to a new lifecycle status.
 */
public record OrderStatusChangedEvent(Order order, OrderStatus newStatus) {
}
