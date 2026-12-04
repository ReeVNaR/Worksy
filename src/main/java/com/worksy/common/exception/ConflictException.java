package com.worksy.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation conflicts with existing unique state (e.g., duplicate email or code).
 */
public class ConflictException extends AppException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
