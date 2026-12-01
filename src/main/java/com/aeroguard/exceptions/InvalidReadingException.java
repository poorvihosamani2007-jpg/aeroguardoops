package com.aeroguard.exceptions;

/**
 * Thrown when pollutant concentrations, meteorological measurements, or timestamps violate physical limits.
 */
public class InvalidReadingException extends ValidationException {

    public InvalidReadingException(String message) {
        super(message);
    }

    public InvalidReadingException(String message, Throwable cause) {
        super(message, cause);
    }
}
