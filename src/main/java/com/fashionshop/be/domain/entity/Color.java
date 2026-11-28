package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "colors")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Color extends BaseEntity {

    private static final String DEFAULT_HEX = "#221f20";

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(name = "hex_code", nullable = false, length = 20)
    private String hexCode = DEFAULT_HEX;

    @Builder
    private Color(String name, String hexCode) {
        validateName(name);
        this.name = name.trim();
        this.hexCode = (hexCode == null || hexCode.isBlank()) ? DEFAULT_HEX : hexCode.trim();
    }

    private static void validateName(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            throw new BusinessException(ErrorCode.COLOR_NAME_EMPTY);
        }
    }

    public void rename(String newName) {
        validateName(newName);
        this.name = newName.trim();
    }

    public void updateHexCode(String newHexCode) {
        if (newHexCode != null && !newHexCode.isBlank()) {
            this.hexCode = newHexCode.trim();
        }
    }

    public void updateDetails(String newName, String newHexCode) {
        if (newName != null && !newName.isBlank()) {
            rename(newName);
        }
        if (newHexCode != null && !newHexCode.isBlank()) {
            updateHexCode(newHexCode);
        }
    }
}

