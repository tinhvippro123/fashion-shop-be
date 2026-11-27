package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.enums.VoucherStatus;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.pattern.discount.DiscountStrategy;
import com.fashionshop.be.pattern.discount.DiscountStrategyFactory;
import com.fashionshop.be.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Single Responsibility Service:
 * Handles public voucher listing and discount validation using Strategy + Factory pattern.
 */
@Service
@RequiredArgsConstructor
public class VoucherQueryService {

    private final VoucherRepository voucherRepository;
    private final DiscountStrategyFactory discountStrategyFactory;

    @Transactional(readOnly = true)
    public List<OrderDtos.VoucherDto> getActiveVouchers() {
        LocalDateTime now = LocalDateTime.now();
        return voucherRepository.findByStatusOrderByCreatedAtDesc(VoucherStatus.ACTIVE)
                .stream()
                .filter(v -> (v.getStartDate() == null || !now.isBefore(v.getStartDate()))
                        && (v.getEndDate() == null || !now.isAfter(v.getEndDate()))
                        && (v.getUsageLimit() == null || v.getUsedCount() < v.getUsageLimit()))
                .map(CatalogMapper::toVoucherDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderDtos.ValidateVoucherResponse validateVoucher(OrderDtos.ValidateVoucherRequest request) {
        Voucher voucher = voucherRepository.findByCodeIgnoreCase(request.getCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VOUCHER_NOT_FOUND));

        voucher.validateApplicable(request.getSubtotal(), LocalDateTime.now());
        DiscountStrategy strategy = discountStrategyFactory.getStrategy(voucher.getDiscountType());
        BigDecimal discount = strategy.calculateDiscount(request.getSubtotal(), voucher);
        BigDecimal finalSubtotal = request.getSubtotal().subtract(discount).max(BigDecimal.ZERO);

        return OrderDtos.ValidateVoucherResponse.builder()
                .code(voucher.getCode())
                .name(voucher.getName())
                .discountAmount(discount)
                .subtotal(request.getSubtotal())
                .finalSubtotal(finalSubtotal)
                .build();
    }
}
