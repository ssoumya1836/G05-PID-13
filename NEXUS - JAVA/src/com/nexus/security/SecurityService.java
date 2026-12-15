package com.nexus.security;

import com.nexus.dao.BookingDAO;
import com.nexus.dao.ClubDAO;
import com.nexus.dao.EventDAO;
import com.nexus.dao.MembershipDAO;
import com.nexus.dao.UserDAO;
import com.nexus.exception.AuthorizationException;
import com.nexus.model.Role;
import com.nexus.model.SessionContext;
import com.nexus.util.AuditLogger;
import com.nexus.util.PasswordUtil;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SecurityService — Centralizes RBAC, ownership checks, admin re-authentication,
 * and thread-safe login brute-force lockout protection.
 */
public final class SecurityService {

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final long LOCKOUT_DURATION_MS = 60_000L; // 60 seconds cooldown

    private static final ConcurrentHashMap<String, AttemptRecord> LOGIN_ATTEMPTS = new ConcurrentHashMap<>();

    private SecurityService() {}

    private static final class AttemptRecord {
        int failures;
        long lockedUntilMs;
    }

    /** Clears all lockout state (primarily for unit tests). */
    public static void resetAllLoginAttempts() {
        LOGIN_ATTEMPTS.clear();
    }

    /** Allows an administrator to manually clear a brute-force lockout for a user email. */
    public static boolean unlockAccount(String email) {
        if (email == null || email.trim().isEmpty()) return false;
        String key = email.trim().toLowerCase();
        boolean existed = LOGIN_ATTEMPTS.remove(key) != null;
        if (existed) {
            AuditLogger.log("INFO", "ADMIN", "ACCOUNT_UNLOCKED", "Email=" + key);
        }
        return existed;
    }

    /** Returns true if the given email is currently in a cooldown lockout. */
    public static boolean isLockedOut(String email) {
        if (email == null) return false;
        AttemptRecord rec = LOGIN_ATTEMPTS.get(email.trim().toLowerCase());
        if (rec == null) return false;
        synchronized (rec) {
            return rec.lockedUntilMs > System.currentTimeMillis();
        }
    }

    /** Checks whether the given email is currently locked out due to repeated failed logins. */
    public static void checkLoginAllowed(String email) throws AuthorizationException {
        if (email == null) return;
        String key = email.trim().toLowerCase();
        AttemptRecord rec = LOGIN_ATTEMPTS.get(key);
        if (rec == null) return;
        synchronized (rec) {
            long now = System.currentTimeMillis();
            if (rec.lockedUntilMs > now) {
                long remainingSec = Math.max(1L, (rec.lockedUntilMs - now + 999) / 1000);
                throw new AuthorizationException(
                    "Account temporarily locked after repeated failed attempts. Retry in " + remainingSec + "s.");
            }
            if (rec.lockedUntilMs != 0L && rec.lockedUntilMs <= now) {
                rec.failures = 0;
                rec.lockedUntilMs = 0L;
            }
        }
    }

    /** Records a failed login attempt and triggers a cooldown lockout after MAX_FAILED_ATTEMPTS. */
    public static int recordLoginFailure(String email) {
        if (email == null) return 0;
        String key = email.trim().toLowerCase();
        AttemptRecord rec = LOGIN_ATTEMPTS.computeIfAbsent(key, k -> new AttemptRecord());
        synchronized (rec) {
            rec.failures++;
            if (rec.failures >= MAX_FAILED_ATTEMPTS) {
                rec.lockedUntilMs = System.currentTimeMillis() + LOCKOUT_DURATION_MS;
                AuditLogger.log("WARN", key, "LOGIN_LOCKOUT",
                    "Account locked for " + (LOCKOUT_DURATION_MS / 1000) + "s after " + rec.failures + " failed attempts");
            } else {
                AuditLogger.log("WARN", key, "LOGIN_FAILED", "Failed attempt #" + rec.failures);
            }
            return rec.failures;
        }
    }

    /** Clears failed attempt counter on successful login. */
    public static void recordLoginSuccess(SessionContext session) {
        LOGIN_ATTEMPTS.remove(session.getEmail().toLowerCase());
        AuditLogger.log("INFO", session.getEmail(), "LOGIN_SUCCESS",
            "Role=" + session.getRole() + ", Session=" + session.getSessionId());
    }

    /** Enforces that the active session holds the required role. */
    public static void requireRole(SessionContext session, Role expectedRole) throws AuthorizationException {
        if (session == null) {
            throw new AuthorizationException("Authentication required. Please sign in first.");
        }
        if (session.getRole() != expectedRole) {
            AuditLogger.log("WARN", session.getEmail(), "RBAC_DENIED",
                "Expected=" + expectedRole + ", Actual=" + session.getRole());
            throw new AuthorizationException(
                "Access denied: " + expectedRole + " privileges are required for this action.");
        }
    }

    /** Enforces that a coordinator owns the target club (or user is ADMIN). */
    public static void requireClubCoordinator(SessionContext session, int clubId)
            throws AuthorizationException, SQLException {
        if (session == null) {
            throw new AuthorizationException("Authentication required.");
        }
        if (session.getRole() == Role.ADMIN) return;
        requireRole(session, Role.COORDINATOR);
        Integer coordId = ClubDAO.coordinatorOf(clubId);
        if (coordId == null || coordId != session.getUserId()) {
            AuditLogger.log("WARN", session.getEmail(), "CLUB_AUTH_DENIED", "ClubID=" + clubId);
            throw new AuthorizationException("Permission denied: You are not the assigned coordinator for Club #" + clubId + ".");
        }
    }

    /** Enforces that a coordinator owns the club hosting the target event (or user is ADMIN). */
    public static void requireEventCoordinator(SessionContext session, int eventId)
            throws AuthorizationException, SQLException {
        if (session == null) {
            throw new AuthorizationException("Authentication required.");
        }
        if (session.getRole() == Role.ADMIN) return;
        requireRole(session, Role.COORDINATOR);
        Integer clubId = EventDAO.getClubId(eventId);
        if (clubId == null) {
            throw new AuthorizationException("Event #" + eventId + " is campus-wide or does not exist.");
        }
        Integer coordId = ClubDAO.coordinatorOf(clubId);
        if (coordId == null || coordId != session.getUserId()) {
            AuditLogger.log("WARN", session.getEmail(), "EVENT_AUTH_DENIED", "EventID=" + eventId);
            throw new AuthorizationException("Permission denied: Event #" + eventId + " belongs to another club.");
        }
    }

    /** Enforces that a coordinator owns the club for the given booking pass. */
    public static void requireBookingCoordinator(SessionContext session, int bookingId)
            throws AuthorizationException, SQLException {
        Map<String, Object> booking = BookingDAO.find(bookingId);
        if (booking == null) {
            throw new AuthorizationException("Booking pass #" + bookingId + " not found.");
        }
        int eventId = ((Number) booking.get("eventId")).intValue();
        requireEventCoordinator(session, eventId);
    }

    /** Enforces that a student owns the given booking pass. */
    public static Map<String, Object> requireBookingOwner(SessionContext session, int bookingId)
            throws AuthorizationException, SQLException {
        if (session == null) {
            throw new AuthorizationException("Authentication required.");
        }
        Map<String, Object> booking = BookingDAO.find(bookingId);
        if (booking == null) {
            throw new AuthorizationException("Booking pass #" + bookingId + " not found.");
        }
        int ownerId = ((Number) booking.get("userId")).intValue();
        if (ownerId != session.getUserId()) {
            AuditLogger.log("WARN", session.getEmail(), "TICKET_AUTH_DENIED", "BookingID=" + bookingId);
            throw new AuthorizationException("Authorization denied: Ticket #" + bookingId + " belongs to another student.");
        }
        return booking;
    }

    /** Enforces that a student owns the given membership request and it is still PENDING. */
    public static Map<String, Object> requirePendingMembershipOwner(SessionContext session, int requestId)
            throws AuthorizationException, SQLException {
        if (session == null) {
            throw new AuthorizationException("Authentication required.");
        }
        Map<String, Object> req = MembershipDAO.find(requestId);
        if (req == null) {
            throw new AuthorizationException("Membership request #" + requestId + " not found.");
        }
        int ownerId = ((Number) req.get("userId")).intValue();
        if (ownerId != session.getUserId()) {
            AuditLogger.log("WARN", session.getEmail(), "MEMBERSHIP_AUTH_DENIED", "RequestID=" + requestId);
            throw new AuthorizationException("Authorization denied: Request #" + requestId + " belongs to another student.");
        }
        if (!"PENDING".equalsIgnoreCase(String.valueOf(req.get("status")))) {
            throw new AuthorizationException("Only PENDING membership requests can be withdrawn.");
        }
        return req;
    }

    /** Prevents an admin from accidentally demoting their own active administrator account. */
    public static void preventSelfDemotion(SessionContext session, int targetUserId, String newRole)
            throws AuthorizationException {
        if (session != null && session.getUserId() == targetUserId && !"ADMIN".equalsIgnoreCase(newRole)) {
            AuditLogger.log("WARN", session.getEmail(), "SELF_DEMOTION_BLOCKED", "TargetRole=" + newRole);
            throw new AuthorizationException("Security guard: You cannot demote your own currently active ADMIN account.");
        }
    }

    /** Re-verifies the logged-in user's password against the database before sensitive operations. */
    public static boolean verifyCurrentUserPassword(SessionContext session, String enteredPassword)
            throws SQLException {
        if (session == null || enteredPassword == null) return false;
        Map<String, Object> freshUser = UserDAO.findById(session.getUserId());
        if (freshUser == null) return false;
        String storedHash = String.valueOf(freshUser.get("passwordHash"));
        boolean ok = PasswordUtil.verify(enteredPassword, storedHash);
        if (!ok) {
            AuditLogger.log("WARN", session.getEmail(), "REAUTH_FAILED", "Sensitive operation password mismatch");
        }
        return ok;
    }
}
