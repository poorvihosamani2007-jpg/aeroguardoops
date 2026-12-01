package com.aeroguard.exceptions;

/**
 * Root checked exception for all AeroGuard domain, validation, authentication, and persistence errors.
 */
public class AeroGuardException extends Exception {

    public AeroGuardException(String message) {
        super(message);
    }

    public AeroGuardException(String message, Throwable cause) {
        super(message, cause);
    }
}
