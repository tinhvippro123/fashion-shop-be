package com.fashionshop.be.pattern.discount;

import com.fashionshop.be.domain.enums.DiscountType;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Factory Pattern compliant with Open/Closed Principle (OCP) & Dependency Inversion Principle (DIP):
 * Automatically registers all DiscountStrategy implementations via Spring DI without modifying the factory
 * when new discount types are introduced.
 */
@Component
public class DiscountStrategyFactory {

    private final Map<DiscountType, DiscountStrategy> strategies = new EnumMap<>(DiscountType.class);

    @Autowired
    public DiscountStrategyFactory(List<DiscountStrategy> strategyList) {
        if (strategyList != null) {
            for (DiscountStrategy strategy : strategyList) {
                if (strategy != null && strategy.getSupportedType() != null) {
                    strategies.put(strategy.getSupportedType(), strategy);
                }
            }
        }
    }

    public DiscountStrategyFactory(DiscountStrategy... strategyArray) {
        this(strategyArray == null ? List.of() : List.of(strategyArray));
    }

    public DiscountStrategy getStrategy(DiscountType discountType) {
        if (discountType == null) {
            throw new BusinessException(ErrorCode.INVALID_KEY);
        }
        DiscountStrategy strategy = strategies.get(discountType);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.INVALID_KEY);
        }
        return strategy;
    }
}
