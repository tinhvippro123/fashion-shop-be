package com.fashionshop.be.domain.entity;

import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ForbiddenException;
import com.fashionshop.be.exception.ResourceNotFoundException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    @Column(nullable = false, unique = true, length = 180)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 25)
    private String phone;

    @Column(length = 20)
    private String gender = "FEMALE";

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role = Role.CUSTOMER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserStatus status = UserStatus.ACTIVE;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("isDefault DESC, id DESC")
    private List<UserAddress> addresses = new ArrayList<>();

    @Builder
    private User(
            String email,
            String passwordHash,
            String fullName,
            String phone,
            String gender,
            LocalDate dateOfBirth,
            String avatarUrl,
            Role role,
            UserStatus status
    ) {
        validateBirthDate(dateOfBirth);
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phone = phone;
        this.gender = normalizeGender(gender);
        this.dateOfBirth = dateOfBirth;
        this.avatarUrl = avatarUrl;
        this.role = role != null ? role : Role.CUSTOMER;
        this.status = status != null ? status : UserStatus.ACTIVE;
        this.addresses = new ArrayList<>();
    }

    public static void validateBirthDate(LocalDate dob) {
        if (dob == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        LocalDate minDate = today.minusYears(100);
        LocalDate maxDate = today.minusYears(13);
        if (dob.isBefore(minDate) || dob.isAfter(maxDate)) {
            throw new BusinessException(ErrorCode.INVALID_BIRTH_DATE);
        }
    }

    public static String normalizeGender(String raw) {
        if (raw == null || raw.isBlank()) {
            return "FEMALE";
        }
        String upper = raw.trim().toUpperCase();
        if ("NAM".equals(upper) || "MALE".equals(upper)) {
            return "MALE";
        }
        if ("KHÁC".equals(upper) || "KHAC".equals(upper) || "OTHER".equals(upper)) {
            return "OTHER";
        }
        return "FEMALE";
    }

    public void updateProfile(
            String fullName,
            String phone,
            String gender,
            LocalDate dateOfBirth,
            String avatarUrl
    ) {
        if (fullName != null && !fullName.isBlank()) {
            this.fullName = fullName.trim();
        }
        if (phone != null) {
            this.phone = phone.trim();
        }
        if (gender != null && !gender.isBlank()) {
            this.gender = normalizeGender(gender);
        }
        if (dateOfBirth != null) {
            validateBirthDate(dateOfBirth);
            this.dateOfBirth = dateOfBirth;
        }
        if (avatarUrl != null) {
            this.avatarUrl = avatarUrl.trim();
        }
    }

    public void changePasswordHash(String newPasswordHash) {
        if (newPasswordHash == null || newPasswordHash.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.passwordHash = newPasswordHash;
    }

    public boolean fillPhoneIfAbsent(String candidatePhone) {
        if ((this.phone == null || this.phone.isBlank()) && candidatePhone != null && !candidatePhone.isBlank()) {
            this.phone = candidatePhone.trim();
            return true;
        }
        return false;
    }

    public boolean attachAvatarIfAbsent(String candidateAvatarUrl) {
        if ((this.avatarUrl == null || this.avatarUrl.isBlank())
                && candidateAvatarUrl != null
                && !candidateAvatarUrl.isBlank()) {
            this.avatarUrl = candidateAvatarUrl.trim();
            return true;
        }
        return false;
    }

    public List<UserAddress> getAddresses() {
        return Collections.unmodifiableList(this.addresses);
    }

    public List<UserAddress> getAddressesSorted() {
        return this.addresses.stream()
                .sorted(Comparator.comparing(UserAddress::isDefault).reversed()
                        .thenComparing(a -> a.getId() == null ? Long.MAX_VALUE : a.getId(), Comparator.reverseOrder()))
                .toList();
    }

    public UserAddress findOwnedAddress(Long addressId) {
        if (addressId == null) {
            throw new ResourceNotFoundException(ErrorCode.ADDRESS_NOT_FOUND);
        }
        return this.addresses.stream()
                .filter(a -> addressId.equals(a.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ADDRESS_NOT_FOUND));
    }

    public UserAddress updateAddress(
            Long addressId,
            String recipientName,
            String phone,
            String province,
            String district,
            String ward,
            String streetAddress,
            String fullAddress,
            boolean requestedDefault
    ) {
        UserAddress target = findOwnedAddress(addressId);
        target.updateDetails(recipientName, phone, province, district, ward, streetAddress, fullAddress);
        target.rebalanceDefaultAmong(this.addresses, requestedDefault);
        return target;
    }

    public void addAddress(UserAddress address) {
        if (address != null) {
            address.assignToUser(this);
            boolean makeDefault = this.addresses.isEmpty() || address.isDefault();
            if (makeDefault) {
                this.addresses.forEach(UserAddress::unmarkDefault);
                address.markAsDefault();
            }
            this.addresses.add(address);
        }
    }

    public void selectDefaultAddress(UserAddress target) {
        if (target == null) {
            return;
        }
        for (UserAddress addr : this.addresses) {
            if (addr == target || (target.getId() != null && target.getId().equals(addr.getId()))) {
                addr.markAsDefault();
            } else {
                addr.unmarkDefault();
            }
        }
    }

    public void removeAddress(UserAddress address) {
        if (address == null) {
            return;
        }
        boolean wasDefault = address.isDefault();
        if (this.addresses.remove(address)) {
            address.assignToUser(null);
            if (wasDefault && !this.addresses.isEmpty()) {
                this.addresses.get(0).markAsDefault();
            }
        }
    }

    public boolean isAdmin() {
        return this.role == Role.ADMIN;
    }

    public boolean isActiveAccount() {
        return this.status == UserStatus.ACTIVE;
    }

    public void ensureActiveAccount() {
        if (!isActiveAccount()) {
            throw new ForbiddenException(ErrorCode.ACCOUNT_LOCKED);
        }
    }

    public boolean syncShippingAddressIfAbsent(
            String recipientName,
            String candidatePhone,
            String rawShippingAddress
    ) {
        if (rawShippingAddress == null || rawShippingAddress.isBlank()) {
            return false;
        }
        String normalizedTarget = UserAddress.normalizeForComparison(rawShippingAddress);
        boolean alreadyExists = this.addresses.stream().anyMatch(a ->
                a.getFullAddress() != null
                        && UserAddress.normalizeForComparison(a.getFullAddress()).equals(normalizedTarget)
        );
        if (alreadyExists) {
            return false;
        }

        UserAddress.ParsedAddress parsed = UserAddress.parseRawAddress(rawShippingAddress);
        String resolvedName = (recipientName != null && !recipientName.isBlank())
                ? recipientName.trim()
                : (this.fullName != null && !this.fullName.isBlank() ? this.fullName : "Khách hàng");
        String resolvedPhone = (candidatePhone != null && !candidatePhone.isBlank())
                ? candidatePhone.trim()
                : (this.phone != null && !this.phone.isBlank() ? this.phone : "0900000000");

        UserAddress newAddress = UserAddress.builder()
                .user(this)
                .recipientName(resolvedName)
                .phone(resolvedPhone)
                .province(parsed.province())
                .district(parsed.district())
                .ward(parsed.ward())
                .streetAddress(parsed.streetAddress())
                .fullAddress(parsed.fullAddress())
                .isDefault(this.addresses.isEmpty())
                .build();
        addAddress(newAddress);
        fillPhoneIfAbsent(resolvedPhone);
        return true;
    }

    public void lockAccount() {
        this.status = UserStatus.BANNED;
    }

    public void unlockAccount() {
        this.status = UserStatus.ACTIVE;
    }
}
