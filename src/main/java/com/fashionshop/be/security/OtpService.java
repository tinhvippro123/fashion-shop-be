package com.fashionshop.be.security;

/**
 * Dependency Inversion Port (DIP & ISP):
 * Abstracts one-time password issuance, cooldown throttling, and single-use verification
 * away from AuthService (e.g. allowing seamless swap from in-memory store to Redis).
 */
public interface OtpService {

    int getExpirySeconds();

    String issueOtp(OtpPurpose purpose, String email);

    void verifyAndConsumeOtp(OtpPurpose purpose, String email, String submittedCode);

    String peekActiveOtp(OtpPurpose purpose, String email);
}
