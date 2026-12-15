package com.eventsphere.eventsphere.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when client input violates business validation rules.
 */
public class BadRequestException extends BusinessException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
