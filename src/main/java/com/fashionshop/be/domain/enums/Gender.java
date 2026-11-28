package com.fashionshop.be.domain.enums;

import lombok.Getter;

import java.util.Locale;

/**
 * Domain Policy Enum (GRASP Information Expert):
 * Encapsulates user gender values, Vietnamese display labels, and tolerant input parsing.
 */
@Getter
public enum Gender {
    FEMALE("Nữ"),
    MALE("Nam"),
    OTHER("Khác");

    private final String displayName;

    Gender(String displayName) {
        this.displayName = displayName;
    }

    public static Gender fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return FEMALE;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("NAM".equals(upper) || "MALE".equals(upper)) {
            return MALE;
        }
        if ("KHÁC".equals(upper) || "KHAC".equals(upper) || "OTHER".equals(upper)) {
            return OTHER;
        }
        return FEMALE;
    }

    public static Gender fromOptionalString(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return fromString(raw);
    }
}
