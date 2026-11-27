package com.fashionshop.be.pattern.payment;

/**
 * Value Object returned by PaymentStrategy implementations so no strategy returns raw null.
 */
public record PaymentInitResult(boolean requiresRedirect, String redirectUrl) {

    public static PaymentInitResult noRedirect() {
        return new PaymentInitResult(false, null);
    }

    public static PaymentInitResult redirectTo(String url) {
        if (url == null || url.isBlank()) {
            return noRedirect();
        }
        return new PaymentInitResult(true, url);
    }
}
