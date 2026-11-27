package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.PaymentMethod;

/**
 * Strategy Pattern (OOP Abstraction & Polymorphism):
 * Abstracts payment initiation workflow across different payment methods (COD, Bank Transfer, VNPay).
 */
public interface PaymentStrategy {
    PaymentMethod getSupportedMethod();

    PaymentInitResult initiatePayment(Order order, String clientIp);
}
