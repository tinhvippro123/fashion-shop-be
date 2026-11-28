package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Voucher;
import com.fashionshop.be.domain.enums.DiscountType;
import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Single Responsibility Service:
 * Coordinates Admin Voucher persistence while delegating campaign invariants and lifecycle rules to Voucher.
 */
@Service
@RequiredArgsConstructor
public class AdminVoucherService {

    private final VoucherRepository voucherRepository;

    @Transactional(readOnly = true)
    public List<OrderDtos.VoucherDto> getAllVouchers() {
        return voucherRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(CatalogMapper::toVoucherDto)
                .toList();
    }

    @Transactional
    public OrderDtos.VoucherDto createVoucher(OrderDtos.VoucherUpsertRequest request) {
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (voucherRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessException(ErrorCode.VOUCHER_ALREADY_EXISTS);
        }
        DiscountType type = parseDiscountType(request.getDiscountType());

        Voucher voucher = Voucher.createCampaign(
                code,
                request.getName(),
                type,
                request.getDiscountValue(),
                request.getMinOrderValue(),
                request.getMaxDiscountAmount(),
                request.getStartDate(),
                request.getEndDate(),
                request.getUsageLimit(),
                LocalDateTime.now()
        );

        return CatalogMapper.toVoucherDto(voucherRepository.save(voucher));
    }

    @Transactional
    public OrderDtos.VoucherDto updateVoucher(Long id, OrderDtos.VoucherUpsertRequest request) {
        Voucher voucher = voucherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VOUCHER_NOT_FOUND));
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        voucherRepository.findByCodeIgnoreCase(code)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BusinessException(ErrorCode.VOUCHER_ALREADY_EXISTS);
                });
        DiscountType type = parseDiscountType(request.getDiscountType());

        voucher.updateDetails(
                code,
                request.getName(),
                type,
                request.getDiscountValue(),
                request.getMinOrderValue(),
                request.getMaxDiscountAmount(),
                request.getStartDate(),
                request.getEndDate(),
                request.getUsageLimit(),
                LocalDateTime.now()
        );

        return CatalogMapper.toVoucherDto(voucherRepository.save(voucher));
    }

    @Transactional
    public OrderDtos.VoucherDto changeVoucherAction(Long id, String action) {
        Voucher voucher = voucherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VOUCHER_NOT_FOUND));
        switch (action.trim().toUpperCase(Locale.ROOT)) {
            case "START_NOW" -> voucher.startNow();
            case "END_EARLY" -> voucher.endEarly();
            case "CANCEL" -> voucher.cancel();
            default -> throw new BusinessException(ErrorCode.INVALID_KEY);
        }
        return CatalogMapper.toVoucherDto(voucherRepository.save(voucher));
    }

    private DiscountType parseDiscountType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
        try {
            return DiscountType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
    }
}
