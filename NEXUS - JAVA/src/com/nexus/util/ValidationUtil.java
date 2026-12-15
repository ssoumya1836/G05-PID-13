package com.nexus.util;

import com.nexus.exception.ValidationException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Set;

/**
 * ValidationUtil — Centralized input validation & sanitization helpers.
 * Eliminates duplicate validation logic across AuthCLI, StudentCLI, CoordinatorCLI, and AdminCLI.
 */
public final class ValidationUtil {

    private static final DateTimeFormatter STRICT_DATE =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private static final Set<String> VALID_CLUB_SOURCES = Set.of("OSA", "OSL", "OTHER");
    private static final Set<String> VALID_EVENT_STATUSES = Set.of("OPEN", "DONE", "CANCELLED");

    private ValidationUtil() {}

    /** Validates non-empty text within max length and strips dangerous control characters. */
    public static String validateText(String input, String fieldName, int minLen, int maxLen)
            throws ValidationException {
        if (input == null) {
            throw new ValidationException(fieldName + " cannot be null.");
        }
        String cleaned = input.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "").trim();
        if (cleaned.length() < minLen) {
            throw new ValidationException(fieldName + " must be at least " + minLen + " characters.");
        }
        if (cleaned.length() > maxLen) {
            throw new ValidationException(fieldName + " must not exceed " + maxLen + " characters.");
        }
        return cleaned;
    }

    /** Validates Chitkara University email format. */
    public static String validateChitkaraEmail(String email) throws ValidationException {
        if (email == null) {
            throw new ValidationException("Email cannot be blank.");
        }
        String trimmed = email.trim().toLowerCase();
        if (trimmed.contains(" ") || !trimmed.endsWith("@chitkara.edu.in")) {
            throw new ValidationException("Email must be a valid @chitkara.edu.in address with no spaces.");
        }
        int atIndex = trimmed.indexOf('@');
        if (atIndex <= 0 || atIndex != trimmed.lastIndexOf('@')) {
            throw new ValidationException("Email format is invalid.");
        }
        String localPart = trimmed.substring(0, atIndex);
        if (!localPart.matches("[a-z0-9._-]+")) {
            throw new ValidationException("Email username contains invalid characters.");
        }
        return trimmed;
    }

    /** Validates Chitkara 10-digit university roll number. */
    public static String validateRollNo(String rollNo) throws ValidationException {
        if (rollNo == null) {
            throw new ValidationException("Roll number cannot be blank.");
        }
        String trimmed = rollNo.trim();
        if (!trimmed.matches("\\d{10}")) {
            throw new ValidationException("Roll number must contain exactly 10 digits.");
        }
        return trimmed;
    }

    /**
     * Enforces password policy: >= 8 chars, uppercase, lowercase, digit, special char, no whitespace.
     */
    public static String validatePasswordStrength(String password) throws ValidationException {
        if (password == null || password.length() < 8) {
            throw new ValidationException("Password must be at least 8 characters long.");
        }
        if (password.length() > 72) {
            throw new ValidationException("Password must not exceed 72 characters.");
        }
        boolean hasUpper = false, hasLower = false, hasDigit = false, hasSpecial = false;
        for (char ch : password.toCharArray()) {
            if (Character.isWhitespace(ch)) {
                throw new ValidationException("Password must not contain spaces.");
            }
            if (Character.isUpperCase(ch)) hasUpper = true;
            else if (Character.isLowerCase(ch)) hasLower = true;
            else if (Character.isDigit(ch)) hasDigit = true;
            else hasSpecial = true;
        }
        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            throw new ValidationException(
                "Password must include uppercase, lowercase, digit, and special character (e.g. Campus@2026).");
        }
        return password;
    }

    /** Validates strict YYYY-MM-DD calendar date (e.g. rejects 2026-02-30). */
    public static LocalDate validateIsoDate(String dateStr, boolean allowPast) throws ValidationException {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            throw new ValidationException("Date cannot be blank. Expected format: YYYY-MM-DD.");
        }
        try {
            LocalDate date = LocalDate.parse(dateStr.trim(), STRICT_DATE);
            if (!allowPast && date.isBefore(LocalDate.now())) {
                throw new ValidationException("Event date cannot be in the past (" + date + ").");
            }
            return date;
        } catch (DateTimeParseException e) {
            throw new ValidationException("Invalid date '" + dateStr + "'. Use valid calendar date YYYY-MM-DD.");
        }
    }

    /** Validates club governing body source. */
    public static String validateClubSource(String source) throws ValidationException {
        if (source == null) {
            throw new ValidationException("Governing body cannot be blank.");
        }
        String upper = source.trim().toUpperCase();
        if (!VALID_CLUB_SOURCES.contains(upper)) {
            throw new ValidationException("Governing body must be one of: OSA, OSL, OTHER.");
        }
        return upper;
    }

    /** Validates event lifecycle status. */
    public static String validateEventStatus(String status) throws ValidationException {
        if (status == null) {
            throw new ValidationException("Event status cannot be blank.");
        }
        String upper = status.trim().toUpperCase();
        if (!VALID_EVENT_STATUSES.contains(upper)) {
            throw new ValidationException("Event status must be OPEN, DONE, or CANCELLED.");
        }
        return upper;
    }

    /** Neutralizes CSV formula injection (=, +, -, @) and wraps values safely for CSV export. */
    public static String sanitizeCsvField(Object raw) {
        if (raw == null) return "\"\"";
        String val = String.valueOf(raw).replace("\r", " ").replace("\n", " ");
        if (!val.isEmpty()) {
            char first = val.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                val = "'" + val;
            }
        }
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }

    /** Prevents path traversal in generated file names. */
    public static String sanitizeFileName(String name) {
        if (name == null || name.trim().isEmpty()) return "file";
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
