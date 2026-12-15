package com.eventsphere.eventsphere.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authentication or sensitive endpoint exceeds its allowed request rate.
 */
public class TooManyRequestsException extends BusinessException {

    public TooManyRequestsException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
