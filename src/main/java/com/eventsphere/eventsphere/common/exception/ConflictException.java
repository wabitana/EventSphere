package com.eventsphere.eventsphere.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation conflicts with current resource state or uniqueness constraints.
 */
public class ConflictException extends BusinessException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
