package com.worksy.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a client request violates business or input preconditions.
 */
public class BadRequestException extends AppException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
