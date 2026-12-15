package com.nexus.cli;

import com.nexus.dao.UserDAO;
import com.nexus.exception.AuthorizationException;
import com.nexus.exception.ValidationException;
import com.nexus.model.SessionContext;
import com.nexus.security.SecurityService;
import com.nexus.util.AuditLogger;
import com.nexus.util.PasswordUtil;
import com.nexus.util.ValidationUtil;
import java.sql.SQLException;
import java.util.Map;

/**
 * AuthCLI — Command Line Authentication, Registration & Password Management Controller.
 */
public class AuthCLI {

    public static SessionContext login() {
        ConsoleUtil.section("Account Sign In");

        String email = ConsoleUtil.readRequiredString("Enter Chitkara Email").trim().toLowerCase();
        if (email.contains(" ") || !email.contains("@")) {
            ConsoleUtil.error("Please enter a valid email address.");
            return null;
        }

        try {
            SecurityService.checkLoginAllowed(email);
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
            return null;
        }

        String password = ConsoleUtil.readPassword("Enter Password");

        try {
            Map<String, Object> user = UserDAO.findByEmail(email);

            if (user == null) {
                int attempts = SecurityService.recordLoginFailure(email);
                ConsoleUtil.error("Invalid credentials (" + attempts + "/" + SecurityService.MAX_FAILED_ATTEMPTS + " attempts used).");
                return null;
            }

            String storedHash = user.get("passwordHash") != null
                ? String.valueOf(user.get("passwordHash")) : null;
            if (!PasswordUtil.verify(password, storedHash)) {
                int attempts = SecurityService.recordLoginFailure(email);
                int left = Math.max(0, SecurityService.MAX_FAILED_ATTEMPTS - attempts);
                ConsoleUtil.error("Invalid password. Remaining attempts before temporary lockout: " + left);
                return null;
            }

            SessionContext session = SessionContext.fromUserMap(user);
            SecurityService.recordLoginSuccess(session);
            String roleBadge = switch (session.getRole()) {
                case ADMIN -> "ADMIN";
                case COORDINATOR -> "COORDINATOR / CLUB HEAD";
                case STUDENT -> "STUDENT";
            };
            ConsoleUtil.success("Welcome back, " + session.getName() + " [" + roleBadge + "] [Session " + session.getSessionId() + "]");
            return session;

        } catch (SQLException e) {
            ConsoleUtil.error("Database connection error: " + e.getMessage());
            return null;
        }
    }

    public static void register() {
        ConsoleUtil.section("Student Registration");
        System.out.println("Note: Public self-registration assigns the STUDENT role by default.");

        String name = ConsoleUtil.readValidated("Full Name",
            raw -> ValidationUtil.validateText(raw, "Full Name", 2, 100));

        String email = ConsoleUtil.readValidated("Email (e.g. rollno@chitkara.edu.in)",
            ValidationUtil::validateChitkaraEmail);

        String rollNo = ConsoleUtil.readValidated("Chitkara Roll Number (10 digits)",
            ValidationUtil::validateRollNo);

        String password;
        while (true) {
            String candidate = ConsoleUtil.readPassword("Choose Strong Password (8+ chars, Aa1@)");
            try {
                ValidationUtil.validatePasswordStrength(candidate);
            } catch (ValidationException e) {
                ConsoleUtil.error(e.getMessage());
                continue;
            }
            String confirmPass = ConsoleUtil.readPassword("Confirm Password");
            if (!candidate.equals(confirmPass)) {
                ConsoleUtil.error("Passwords do not match. Please try again.");
                continue;
            }
            password = candidate;
            break;
        }

        try {
            if (UserDAO.findByEmail(email) != null) {
                ConsoleUtil.error("An account with email " + email + " already exists.");
                return;
            }
            if (UserDAO.existsByRollNo(rollNo)) {
                ConsoleUtil.error("An account with roll number " + rollNo + " already exists.");
                return;
            }

            if (!ConsoleUtil.confirm("Do you want to save this account to the database?")) {
                ConsoleUtil.info("Registration cancelled. Account was not saved.");
                return;
            }

            String hash = PasswordUtil.hash(password);
            long id = UserDAO.create(name, email, rollNo, hash);

            if (id > 0) {
                AuditLogger.log("INFO", email, "STUDENT_REGISTERED", "UserID=" + id + ", RollNo=" + rollNo);
                ConsoleUtil.success("Registration successful! Your Student ID is #" + id);
                ConsoleUtil.info("You can now sign in using your email and password.");
            } else {
                ConsoleUtil.error("Failed to save student account.");
            }

        } catch (SQLException e) {
            ConsoleUtil.error("Database error during registration: " + e.getMessage());
        }
    }

    /** Authenticated password update flow available to all portals. */
    public static void changePassword(SessionContext session) {
        ConsoleUtil.section("Change Account Password");
        String current = ConsoleUtil.readPassword("Enter Current Password");
        try {
            if (!SecurityService.verifyCurrentUserPassword(session, current)) {
                ConsoleUtil.error("Current password verification failed.");
                return;
            }

            String nextPassword = ConsoleUtil.readValidated(
                "Enter New Strong Password (8+ chars, Aa1@)",
                ValidationUtil::validatePasswordStrength);

            if (current.equals(nextPassword)) {
                ConsoleUtil.error("New password must be different from your current password.");
                return;
            }

            String confirmPass = ConsoleUtil.readPassword("Confirm New Password");
            if (!nextPassword.equals(confirmPass)) {
                ConsoleUtil.error("Confirmation password does not match.");
                return;
            }

            String newHash = PasswordUtil.hash(nextPassword);
            if (UserDAO.updatePassword(session.getUserId(), newHash)) {
                AuditLogger.log("INFO", session.getEmail(), "PASSWORD_CHANGED", "Session=" + session.getSessionId());
                ConsoleUtil.success("Password updated successfully!");
            } else {
                ConsoleUtil.error("Unable to update password.");
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Database error updating password: " + e.getMessage());
        }
    }
}
