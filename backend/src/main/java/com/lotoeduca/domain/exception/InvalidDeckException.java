package com.lotoeduca.domain.exception;

public class InvalidDeckException extends RuntimeException {

    public InvalidDeckException(String message) {
        super(message);
    }

    public InvalidDeckException(String message, Throwable cause) {
        super(message, cause);
    }
}
