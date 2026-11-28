package com.fashionshop.be.security;

/**
 * Dependency Inversion Port (Adapter / Strategy abstraction):
 * Decouples AuthService from external Google OAuth credential parsing and verification details.
 */
public interface GoogleTokenVerifier {

    GoogleUserProfile verifyAndExtractProfile(String credential);
}
