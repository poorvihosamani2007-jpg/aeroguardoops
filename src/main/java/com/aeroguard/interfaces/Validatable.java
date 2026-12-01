package com.aeroguard.interfaces;

import com.aeroguard.exceptions.ValidationException;

/**
 * Contract for domain entities and payloads capable of self-validating their state.
 */
public interface Validatable {

    void validate() throws ValidationException;
}
