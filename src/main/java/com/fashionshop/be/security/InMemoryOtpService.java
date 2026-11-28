package com.fashionshop.be.security;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryOtpService implements OtpService {

    private static final int OTP_EXPIRY_SECONDS = 300;
    private static final int OTP_RESEND_COOLDOWN_SECONDS = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<OtpKey, OtpEntry> otpStore = new ConcurrentHashMap<>();

    private record OtpKey(OtpPurpose purpose, String email) {
        static OtpKey of(OtpPurpose purpose, String rawEmail) {
            String normalized = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
            return new OtpKey(purpose, normalized);
        }
    }

    private record OtpEntry(String code, Instant expiresAt, Instant createdAt) {
        boolean isExpired(Instant now) {
            return now.isAfter(expiresAt);
        }

        boolean isInCooldown(Instant now) {
            return now.isBefore(createdAt.plusSeconds(OTP_RESEND_COOLDOWN_SECONDS));
        }
    }

    @Override
    public int getExpirySeconds() {
        return OTP_EXPIRY_SECONDS;
    }

    @Override
    public String issueOtp(OtpPurpose purpose, String email) {
        OtpKey key = OtpKey.of(purpose, email);
        Instant now = Instant.now();

        OtpEntry existing = otpStore.get(key);
        if (existing != null && existing.isInCooldown(now)) {
            throw new BusinessException(ErrorCode.OTP_COOLDOWN);
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        otpStore.put(key, new OtpEntry(code, now.plusSeconds(OTP_EXPIRY_SECONDS), now));
        return code;
    }

    @Override
    public void verifyAndConsumeOtp(OtpPurpose purpose, String email, String submittedCode) {
        OtpKey key = OtpKey.of(purpose, email);
        Instant now = Instant.now();

        OtpEntry otpEntry = otpStore.get(key);
        if (otpEntry == null || otpEntry.isExpired(now)) {
            otpStore.remove(key);
            throw new BusinessException(ErrorCode.OTP_EXPIRED);
        }

        String normalizedCode = submittedCode == null ? "" : submittedCode.trim();
        if (!otpEntry.code().equals(normalizedCode)) {
            throw new BusinessException(ErrorCode.OTP_INVALID);
        }
        otpStore.remove(key);
    }

    @Override
    public String peekActiveOtp(OtpPurpose purpose, String email) {
        if (purpose == null || email == null) {
            return null;
        }
        OtpEntry entry = otpStore.get(OtpKey.of(purpose, email));
        if (entry == null || entry.isExpired(Instant.now())) {
            return null;
        }
        return entry.code();
    }
}
