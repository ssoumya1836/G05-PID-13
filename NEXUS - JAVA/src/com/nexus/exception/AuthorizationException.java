package com.nexus.exception;

/**
 * AuthorizationException — Thrown when RBAC, ownership, or account-lockout security checks fail.
 */
public class AuthorizationException extends NexusException {

    public AuthorizationException(String message) {
        super(message);
    }
}
