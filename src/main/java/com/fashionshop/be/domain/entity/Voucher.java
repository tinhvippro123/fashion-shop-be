package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.DiscountType;
import com.fashionshop.be.domain.enums.VoucherStatus;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Entity
@Table(name = "vouchers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Voucher extends BaseEntity {

    private static final BigDecimal MIN_VND_DISCOUNT = new BigDecimal("1000");
    private static final BigDecimal MAX_VND_DISCOUNT = new BigDecimal("50000000");
    private static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100");

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 180)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 30)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "min_order_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal minOrderValue = BigDecimal.ZERO;

    @Column(name = "max_discount_amount", precision = 14, scale = 2)
    private BigDecimal maxDiscountAmount;

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDateTime endDate;

    @Column(name = "usage_limit")
    private Integer usageLimit;

    @Column(name = "used_count", nullable = false)
    private int usedCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private VoucherStatus status = VoucherStatus.ACTIVE;

    @Builder
    private Voucher(
            String code,
            String name,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minOrderValue,
            BigDecimal maxDiscountAmount,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Integer usageLimit,
            Integer usedCount,
            VoucherStatus status
    ) {
        validateVoucherInvariants(discountType, discountValue, minOrderValue, maxDiscountAmount, startDate, endDate);
        int resolvedUsedCount = usedCount == null ? 0 : usedCount;
        if (resolvedUsedCount < 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }

        this.code = code;
        this.name = name;
        this.discountType = discountType;
        this.discountValue = discountValue;
        this.minOrderValue = minOrderValue != null ? minOrderValue : BigDecimal.ZERO;
        this.maxDiscountAmount = maxDiscountAmount;
        this.startDate = startDate;
        this.endDate = endDate;
        this.usageLimit = usageLimit;
        this.usedCount = resolvedUsedCount;
        this.status = status != null ? status : VoucherStatus.ACTIVE;
    }

    private static void validateVoucherInvariants(
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minOrderValue,
            BigDecimal maxDiscountAmount,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {
        if (discountValue != null && discountValue.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
        if (discountType == DiscountType.PERCENTAGE
                && discountValue != null
                && discountValue.compareTo(new BigDecimal("100")) > 0) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
        if (minOrderValue != null && minOrderValue.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
        if (maxDiscountAmount != null && maxDiscountAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new BusinessException(ErrorCode.VOUCHER_DATE_INVALID);
        }
    }

    private static void validateCampaignBounds(
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minOrderValue,
            BigDecimal maxDiscountAmount,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {
        if (discountType == null || discountValue == null || discountValue.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
        }
        validateVoucherInvariants(discountType, discountValue, minOrderValue, maxDiscountAmount, startDate, endDate);
        if (discountType == DiscountType.PERCENTAGE) {
            if (discountValue.compareTo(MAX_PERCENTAGE) > 0) {
                throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
            }
            if (maxDiscountAmount != null
                    && (maxDiscountAmount.compareTo(MIN_VND_DISCOUNT) < 0
                    || maxDiscountAmount.compareTo(MAX_VND_DISCOUNT) > 0)) {
                throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
            }
        } else if (discountType == DiscountType.FIXED_AMOUNT) {
            if (discountValue.compareTo(MIN_VND_DISCOUNT) < 0 || discountValue.compareTo(MAX_VND_DISCOUNT) > 0) {
                throw new BusinessException(ErrorCode.VOUCHER_DISCOUNT_INVALID);
            }
        }
    }

    public static Voucher createCampaign(
            String rawCode,
            String rawName,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minOrderValue,
            BigDecimal maxDiscountAmount,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Integer usageLimit,
            LocalDateTime now
    ) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        String normalizedCode = rawCode.trim().toUpperCase(Locale.ROOT);
        LocalDateTime resolvedNow = now != null ? now : LocalDateTime.now();
        LocalDateTime resolvedStart = startDate != null ? startDate : resolvedNow;
        LocalDateTime resolvedEnd = endDate != null ? endDate : resolvedStart.plusDays(30);
        validateCampaignBounds(discountType, discountValue, minOrderValue, maxDiscountAmount, resolvedStart, resolvedEnd);

        Voucher voucher = Voucher.builder()
                .code(normalizedCode)
                .name((rawName == null || rawName.isBlank()) ? "Voucher " + normalizedCode : rawName.trim())
                .discountType(discountType)
                .discountValue(discountValue)
                .minOrderValue(minOrderValue == null ? BigDecimal.ZERO : minOrderValue)
                .maxDiscountAmount(maxDiscountAmount)
                .startDate(resolvedStart)
                .endDate(resolvedEnd)
                .usageLimit(usageLimit)
                .usedCount(0)
                .build();
        voucher.refreshLifecycleStatus(resolvedNow);
        return voucher;
    }

    public void updateDetails(
            String code,
            String name,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minOrderValue,
            BigDecimal maxDiscountAmount,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Integer usageLimit,
            LocalDateTime now
    ) {
        LocalDateTime resolvedStart = startDate != null ? startDate : this.startDate;
        LocalDateTime resolvedEnd = endDate != null ? endDate : this.endDate;
        validateCampaignBounds(discountType, discountValue, minOrderValue, maxDiscountAmount, resolvedStart, resolvedEnd);

        this.code = code.trim().toUpperCase(Locale.ROOT);
        if (name != null && !name.isBlank()) {
            this.name = name.trim();
        }
        this.discountType = discountType;
        this.discountValue = discountValue;
        this.minOrderValue = minOrderValue != null ? minOrderValue : BigDecimal.ZERO;
        this.maxDiscountAmount = maxDiscountAmount;
        this.startDate = resolvedStart;
        this.endDate = resolvedEnd;
        this.usageLimit = usageLimit;
        refreshLifecycleStatus(now);
    }

    public void updateUsageLimit(Integer newLimit) {
        if (newLimit != null && newLimit <= 0) {
            throw new BusinessException(ErrorCode.INVALID_QUANTITY);
        }
        this.usageLimit = newLimit;
        refreshLifecycleStatus(LocalDateTime.now());
    }

    public boolean isUsableAt(LocalDateTime now) {
        LocalDateTime checkTime = now != null ? now : LocalDateTime.now();
        if (this.status != VoucherStatus.ACTIVE) {
            return false;
        }
        if (this.startDate != null && checkTime.isBefore(this.startDate)) {
            return false;
        }
        if (this.endDate != null && checkTime.isAfter(this.endDate)) {
            return false;
        }
        return this.usageLimit == null || this.usedCount < this.usageLimit;
    }

    public void validateApplicable(BigDecimal orderSubtotal, LocalDateTime now) {
        if (this.status == VoucherStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.VOUCHER_CANCELLED);
        }
        if (this.status == VoucherStatus.EXPIRED || (this.endDate != null && now.isAfter(this.endDate))) {
            throw new BusinessException(ErrorCode.VOUCHER_EXPIRED);
        }
        if (this.status == VoucherStatus.SCHEDULED && this.startDate != null && now.isBefore(this.startDate)) {
            throw new BusinessException(ErrorCode.VOUCHER_NOT_YET_ACTIVE);
        }
        if (this.startDate != null && now.isBefore(this.startDate)) {
            throw new BusinessException(ErrorCode.VOUCHER_NOT_YET_ACTIVE);
        }
        if (this.usageLimit != null && this.usedCount >= this.usageLimit) {
            throw new BusinessException(ErrorCode.VOUCHER_USAGE_LIMIT);
        }
        if (this.minOrderValue != null && orderSubtotal.compareTo(this.minOrderValue) < 0) {
            throw new BusinessException(ErrorCode.VOUCHER_MIN_ORDER);
        }
    }

    public void consumeUsage() {
        if (this.usageLimit != null && this.usedCount >= this.usageLimit) {
            throw new BusinessException(ErrorCode.VOUCHER_USAGE_LIMIT);
        }
        this.usedCount += 1;
        if (this.usageLimit != null && this.usedCount >= this.usageLimit) {
            this.status = VoucherStatus.EXPIRED;
        }
    }

    public void restoreUsage() {
        if (this.usedCount > 0) {
            this.usedCount -= 1;
        }
        LocalDateTime now = LocalDateTime.now();
        if (this.status == VoucherStatus.EXPIRED
                && (this.endDate == null || now.isBefore(this.endDate))
                && (this.usageLimit == null || this.usedCount < this.usageLimit)) {
            this.status = VoucherStatus.ACTIVE;
        }
    }

    public void startNow() {
        LocalDateTime now = LocalDateTime.now();
        if (this.startDate == null || this.startDate.isAfter(now)) {
            this.startDate = now.minusMinutes(1);
        }
        this.status = VoucherStatus.ACTIVE;
    }

    public void endEarly() {
        this.endDate = LocalDateTime.now();
        this.status = VoucherStatus.EXPIRED;
    }

    public void cancel() {
        this.status = VoucherStatus.CANCELLED;
    }

    public void refreshLifecycleStatus(LocalDateTime now) {
        if (this.status == VoucherStatus.CANCELLED) {
            return;
        }
        LocalDateTime checkTime = now != null ? now : LocalDateTime.now();
        if ((this.endDate != null && checkTime.isAfter(this.endDate))
                || (this.usageLimit != null && this.usedCount >= this.usageLimit)) {
            this.status = VoucherStatus.EXPIRED;
        } else if (this.startDate != null && checkTime.isBefore(this.startDate)) {
            this.status = VoucherStatus.SCHEDULED;
        } else {
            this.status = VoucherStatus.ACTIVE;
        }
    }
}
