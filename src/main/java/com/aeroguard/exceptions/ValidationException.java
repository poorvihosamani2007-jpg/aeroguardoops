package com.aeroguard.exceptions;

/**
 * Thrown when form inputs, domain fields, or query filters fail validation rules.
 */
public class ValidationException extends AeroGuardException {

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
