package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.PaymentMethod;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class VnPayPaymentStrategy implements PaymentStrategy {

    private final VnPayUrlGenerator vnPayUrlGenerator;

    @Override
    public PaymentMethod getSupportedMethod() {
        return PaymentMethod.VNPAY;
    }

    @Override
    public PaymentInitResult initiatePayment(Order order, String clientIp) {
        return PaymentInitResult.redirectTo(vnPayUrlGenerator.createVnPayPaymentUrl(order, clientIp));
    }
}
