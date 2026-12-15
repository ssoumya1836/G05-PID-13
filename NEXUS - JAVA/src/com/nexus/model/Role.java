package com.nexus.model;

/**
 * Role — Enumeration of supported user roles in NEXUS CAMPUS.
 */
public enum Role {
    STUDENT,
    COORDINATOR,
    ADMIN;

    public static Role fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Role cannot be blank.");
        }
        return Role.valueOf(value.trim().toUpperCase());
    }
}
