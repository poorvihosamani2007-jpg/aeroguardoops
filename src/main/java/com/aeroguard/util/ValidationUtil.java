package com.aeroguard.util;

import com.aeroguard.exceptions.ValidationException;

import java.time.LocalDate;

/**
 * Static validation helpers for GUI forms, numeric parsing, coordinates, and date ranges.
 */
public final class ValidationUtil {

    private ValidationUtil() {
    }

    public static String requireNonBlank(String value, String fieldName) throws ValidationException {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required and cannot be empty.");
        }
        return value.trim();
    }

    public static double parseDouble(String raw, String fieldName) throws ValidationException {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        try {
            double val = Double.parseDouble(raw.trim());
            if (!Double.isFinite(val)) {
                throw new ValidationException(fieldName + " must be a finite number.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a valid decimal number.");
        }
    }

    public static int parseInt(String raw, String fieldName, int min, int max) throws ValidationException {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < min || val > max) {
                throw new ValidationException(fieldName + " must be between " + min + " and " + max + ".");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a valid whole number.");
        }
    }

    public static void validateDateRange(LocalDate from, LocalDate to) throws ValidationException {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("Start date (" + from + ") cannot be after end date (" + to + ").");
        }
    }

    public static void validateCoordinates(double lat, double lng) throws ValidationException {
        if (!Double.isFinite(lat) || lat < -90.0 || lat > 90.0) {
            throw new ValidationException("Latitude must be between -90.0 and 90.0.");
        }
        if (!Double.isFinite(lng) || lng < -180.0 || lng > 180.0) {
            throw new ValidationException("Longitude must be between -180.0 and 180.0.");
        }
    }
}
