package com.lotoeduca.domain.exception;

import com.lotoeduca.domain.model.RoomErrorCode;

public class RoomDomainException extends RuntimeException {

    private final RoomErrorCode errorCode;

    public RoomDomainException(RoomErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public RoomErrorCode getErrorCode() {
        return errorCode;
    }
}
