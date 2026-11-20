package com.fashionshop.be.exception;

public class BusinessException extends DomainException {
    public BusinessException(ErrorCode errorCode) {
        super(errorCode);
    }
}
