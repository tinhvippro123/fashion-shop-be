package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.PaymentMethod;
import org.springframework.stereotype.Component;

@Component
public class CodPaymentStrategy implements PaymentStrategy {

    @Override
    public PaymentMethod getSupportedMethod() {
        return PaymentMethod.COD;
    }

    @Override
    public PaymentInitResult initiatePayment(Order order, String clientIp) {
        return PaymentInitResult.noRedirect();
    }
}
