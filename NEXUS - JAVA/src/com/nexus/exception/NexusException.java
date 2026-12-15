package com.nexus.exception;

/**
 * NexusException — Base application exception for controlled domain error handling.
 */
public class NexusException extends Exception {

    public NexusException(String message) {
        super(message);
    }

    public NexusException(String message, Throwable cause) {
        super(message, cause);
    }
}
