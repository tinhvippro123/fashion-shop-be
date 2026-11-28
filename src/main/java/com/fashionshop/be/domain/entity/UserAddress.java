package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Entity
@Table(name = "user_addresses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAddress extends BaseEntity {

    private static final Pattern DIACRITICAL_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    public record ParsedAddress(
            String province,
            String district,
            String ward,
            String streetAddress,
            String fullAddress
    ) {
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "recipient_name", nullable = false, length = 150)
    private String recipientName;

    @Column(nullable = false, length = 25)
    private String phone;

    @Column(length = 100)
    private String province;

    @Column(length = 100)
    private String district;

    @Column(length = 100)
    private String ward;

    @Column(name = "street_address", length = 255)
    private String streetAddress;

    @Column(name = "full_address", nullable = false, columnDefinition = "TEXT")
    private String fullAddress;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault = false;

    @Builder
    private UserAddress(
            User user,
            String recipientName,
            String phone,
            String province,
            String district,
            String ward,
            String streetAddress,
            String fullAddress,
            Boolean isDefault
    ) {
        if (recipientName == null || recipientName.isBlank() || fullAddress == null || fullAddress.isBlank()) {
            throw new BusinessException(ErrorCode.ADDRESS_DETAIL_EMPTY);
        }
        this.user = user;
        this.recipientName = recipientName.trim();
        this.phone = phone != null ? phone.trim() : "";
        this.province = province;
        this.district = district;
        this.ward = ward;
        this.streetAddress = streetAddress;
        this.fullAddress = fullAddress.trim();
        this.isDefault = Boolean.TRUE.equals(isDefault);
    }

    void assignToUser(User user) {
        this.user = user;
    }

    public void markAsDefault() {
        this.isDefault = true;
    }

    public void unmarkDefault() {
        this.isDefault = false;
    }

    public static String composeFullAddress(
            String streetAddress,
            String ward,
            String district,
            String province,
            String explicitFullAddress
    ) {
        if (explicitFullAddress != null && !explicitFullAddress.isBlank()) {
            return explicitFullAddress.trim();
        }
        String joined = Stream.of(streetAddress, ward, district, province)
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
        if (joined.isBlank()) {
            throw new BusinessException(ErrorCode.ADDRESS_DETAIL_EMPTY);
        }
        return joined;
    }

    public static ParsedAddress parseRawAddress(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ParsedAddress("", "", "", "", "");
        }
        String full = raw.trim();
        String[] parts = Arrays.stream(full.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);

        if (parts.length >= 4) {
            return new ParsedAddress(
                    parts[parts.length - 1],
                    parts[parts.length - 2],
                    parts[parts.length - 3],
                    String.join(", ", Arrays.copyOfRange(parts, 0, parts.length - 3)),
                    full
            );
        }
        if (parts.length == 3) {
            return new ParsedAddress(parts[2], parts[1], "", parts[0], full);
        }
        if (parts.length == 2) {
            return new ParsedAddress(parts[1], "", "", parts[0], full);
        }
        return new ParsedAddress(parts[0], "", "", parts[0], full);
    }

    public static String normalizeForComparison(String str) {
        if (str == null) {
            return "";
        }
        String normalized = Normalizer.normalize(str, Normalizer.Form.NFD);
        normalized = DIACRITICAL_MARKS.matcher(normalized).replaceAll("");
        normalized = normalized.replace('đ', 'd').replace('Đ', 'd');
        return normalized.replaceAll("[^a-zA-Z0-9]+", " ").trim().toLowerCase(Locale.ROOT);
    }

    public void updateDetails(
            String newRecipientName,
            String newPhone,
            String newProvince,
            String newDistrict,
            String newWard,
            String newStreetAddress,
            String newFullAddress
    ) {
        if (newRecipientName == null || newRecipientName.isBlank()
                || newFullAddress == null || newFullAddress.isBlank()) {
            throw new BusinessException(ErrorCode.ADDRESS_DETAIL_EMPTY);
        }
        this.recipientName = newRecipientName.trim();
        this.phone = newPhone != null ? newPhone.trim() : "";
        this.province = newProvince;
        this.district = newDistrict;
        this.ward = newWard;
        this.streetAddress = newStreetAddress;
        this.fullAddress = newFullAddress.trim();
    }

    public void rebalanceDefaultAmong(List<UserAddress> allAddresses, boolean requestedDefault) {
        List<UserAddress> safeList = allAddresses == null ? List.of() : allAddresses;
        if (requestedDefault || safeList.size() <= 1) {
            for (UserAddress addr : safeList) {
                if (isSameAddress(addr)) {
                    addr.markAsDefault();
                } else {
                    addr.unmarkDefault();
                }
            }
            this.markAsDefault();
        } else if (this.isDefault) {
            this.unmarkDefault();
            safeList.stream()
                    .filter(a -> !isSameAddress(a))
                    .findFirst()
                    .ifPresent(UserAddress::markAsDefault);
        }
    }

    private boolean isSameAddress(UserAddress other) {
        if (other == null) {
            return false;
        }
        if (this == other) {
            return true;
        }
        return this.getId() != null && this.getId().equals(other.getId());
    }
}

