package com.aeroguard.exceptions;

/**
 * Thrown on invalid login credentials or unauthorized role actions.
 */
public class AuthenticationException extends AeroGuardException {

    public AuthenticationException(String message) {
        super(message);
    }
}
