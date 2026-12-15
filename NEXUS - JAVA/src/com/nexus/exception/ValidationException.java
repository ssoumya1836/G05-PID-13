package com.nexus.exception;

/**
 * ValidationException — Thrown when user-supplied input violates format, range, or policy constraints.
 */
public class ValidationException extends NexusException {

    public ValidationException(String message) {
        super(message);
    }
}
