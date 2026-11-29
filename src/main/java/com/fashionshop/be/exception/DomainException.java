package com.fashionshop.be.exception;

import lombok.Getter;

/**
 * Base exception cho toàn bộ logic nghiệp vụ (Domain).
 * Tuyệt đối KHÔNG phụ thuộc vào thư viện Spring Web ở tầng này (không chứa HttpStatus).
 */
@Getter
public abstract class DomainException extends RuntimeException {
    private final ErrorCode errorCode;

    protected DomainException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    protected DomainException(ErrorCode errorCode, String detailMessage) {
        super(detailMessage != null && !detailMessage.isBlank() ? detailMessage : errorCode.getMessage());
        this.errorCode = errorCode;
    }
}

