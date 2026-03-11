package com.fingenius.common.exception;

/**
 * Base application exception for FinGenius AI.
 */
public class FinGeniusException extends RuntimeException {

    private final String errorCode;

    public FinGeniusException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public FinGeniusException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
