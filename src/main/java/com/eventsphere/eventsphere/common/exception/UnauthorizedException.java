package com.eventsphere.eventsphere.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when authentication is missing, invalid, or expired.
 */
public class UnauthorizedException extends BusinessException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
