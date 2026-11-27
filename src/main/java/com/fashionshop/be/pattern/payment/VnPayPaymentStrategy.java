package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class VnPayPaymentStrategy implements PaymentStrategy {

    private final PaymentService paymentService;

    @Override
    public PaymentMethod getSupportedMethod() {
        return PaymentMethod.VNPAY;
    }

    @Override
    public String initiatePayment(Order order, String clientIp) {
        return paymentService.createVnPayPaymentUrl(order, clientIp);
    }
}
