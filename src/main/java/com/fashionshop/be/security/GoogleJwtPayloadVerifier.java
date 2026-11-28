package com.fashionshop.be.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionshop.be.exception.DomainException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.UnauthorizedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;

@Slf4j
@Component
public class GoogleJwtPayloadVerifier implements GoogleTokenVerifier {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Override
    public GoogleUserProfile verifyAndExtractProfile(String credential) {
        if (credential == null || credential.isBlank()) {
            throw new UnauthorizedException(ErrorCode.GOOGLE_AUTH_FAILED);
        }

        try {
            String[] parts = credential.trim().split("\\.");
            if (parts.length < 2) {
                throw new UnauthorizedException(ErrorCode.GOOGLE_AUTH_FAILED);
            }

            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            JsonNode payload = OBJECT_MAPPER.readTree(payloadJson);

            String email = payload.path("email").asText("").trim().toLowerCase(Locale.ROOT);
            String name = payload.path("name").asText("").trim();
            String picture = payload.path("picture").asText(null);

            if (email.isBlank()) {
                throw new UnauthorizedException(ErrorCode.GOOGLE_EMAIL_NOT_FOUND);
            }

            return new GoogleUserProfile(
                    email,
                    !name.isBlank() ? name : "Khách hàng Google",
                    (picture == null || picture.isBlank()) ? null : picture.trim()
            );
        } catch (DomainException de) {
            throw de;
        } catch (Exception e) {
            log.error("[LUXE GOOGLE LOGIN] Lỗi giải mã Google Token: {}", e.getMessage(), e);
            throw new UnauthorizedException(ErrorCode.GOOGLE_AUTH_FAILED);
        }
    }
}
