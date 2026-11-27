package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Factory Pattern for selecting PaymentStrategy at runtime without conditional branching in OrderService.
 */
@Component
public class PaymentStrategyFactory {

    private final Map<PaymentMethod, PaymentStrategy> strategies = new EnumMap<>(PaymentMethod.class);

    @Autowired
    public PaymentStrategyFactory(List<PaymentStrategy> strategyList) {
        if (strategyList != null) {
            for (PaymentStrategy strategy : strategyList) {
                if (strategy != null && strategy.getSupportedMethod() != null) {
                    strategies.put(strategy.getSupportedMethod(), strategy);
                }
            }
        }
    }

    public PaymentStrategyFactory(PaymentStrategy... strategyArray) {
        this(strategyArray == null ? List.of() : List.of(strategyArray));
    }

    public PaymentStrategy getStrategy(PaymentMethod method) {
        PaymentMethod effectiveMethod = method != null ? method : PaymentMethod.COD;
        PaymentStrategy strategy = strategies.get(effectiveMethod);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.PAYMENT_INVALID);
        }
        return strategy;
    }
}
