package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.entity.Order;

/**
 * Dependency Inversion Port (SOLID - DIP):
 * Allows payment strategies to generate gateway redirect URLs without depending on concrete service classes.
 */
@FunctionalInterface
public interface VnPayUrlGenerator {
    String createVnPayPaymentUrl(Order order, String clientIp);
}
