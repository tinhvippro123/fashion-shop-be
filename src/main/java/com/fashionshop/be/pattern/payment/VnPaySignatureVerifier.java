package com.fashionshop.be.pattern.payment;

import java.util.Map;

/**
 * Dependency Inversion & Interface Segregation Port (SOLID - DIP & ISP):
 * Abstracts inbound VNPay callback HMAC-SHA512 signature verification away from PaymentService.
 */
@FunctionalInterface
public interface VnPaySignatureVerifier {
    void verifyCallbackSignature(Map<String, String> queryParams);
}
