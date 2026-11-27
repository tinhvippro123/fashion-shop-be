package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.PaymentMethod;
import org.springframework.stereotype.Component;

@Component
public class BankTransferPaymentStrategy implements PaymentStrategy {

    @Override
    public PaymentMethod getSupportedMethod() {
        return PaymentMethod.BANK_TRANSFER;
    }

    @Override
    public PaymentInitResult initiatePayment(Order order, String clientIp) {
        return PaymentInitResult.noRedirect();
    }
}
