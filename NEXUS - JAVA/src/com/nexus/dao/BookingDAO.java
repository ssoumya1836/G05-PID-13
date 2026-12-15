package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.*;
import java.util.*;

/**
 * BookingDAO — Data Access Object for event bookings / seat reservations.
 *
 * Implements strict transaction isolation and concurrency safety (Member 3 requirements):
 *   1. Atomic seat capacity reservation using SELECT ... FOR UPDATE within a transaction.
 *   2. Prevents race conditions and overbooking.
 *   3. Enforces UNIQUE(user_id, event_id) constraint.
 */
public class BookingDAO {

    private static final String SELECT =
        "SELECT b.id, b.booked_at AS bookedAt, " +
        "u.id AS userId, u.name AS userName, u.email AS userEmail, u.roll_no AS rollNo, " +
        "e.id AS eventId, e.title AS eventTitle, e.event_date AS eventDate, e.event_time AS eventTime, " +
        "e.venue, e.capacity, e.status AS eventStatus, " +
        "c.name AS clubName, " +
        "a.status AS attendanceStatus, a.marked_at AS attendanceMarkedAt " +
        "FROM event_bookings b " +
        "JOIN users u ON u.id = b.user_id " +
        "JOIN events e ON e.id = b.event_id " +
        "LEFT JOIN clubs c ON c.id = e.club_id " +
        "LEFT JOIN attendance a ON a.booking_id = b.id ";

    /**
     * Books a seat for a student atomically using a database transaction with row-level locking.
     * @return generated booking id
     * @throws IllegalStateException if event is not OPEN or capacity is full
     * @throws SQLException if duplicate booking or database failure
     */
    public static long book(int userId, int eventId) throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                // 1. Lock the event row to prevent race conditions during high concurrency
                int capacity = 0;
                String status = "";
                try (PreparedStatement psEvent = c.prepareStatement(
                        "SELECT capacity, status FROM events WHERE id=? FOR UPDATE")) {
                    psEvent.setInt(1, eventId);
                    try (ResultSet rs = psEvent.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Event not found with ID: " + eventId);
                        }
                        capacity = rs.getInt("capacity");
                        status = rs.getString("status");
                    }
                }

                if (!"OPEN".equalsIgnoreCase(status)) {
                    throw new IllegalStateException("Event is closed or already completed (" + status + ")");
                }

                // 2. Count existing bookings for this event
                int currentBooked = 0;
                try (PreparedStatement psCount = c.prepareStatement(
                        "SELECT COUNT(*) FROM event_bookings WHERE event_id=?")) {
                    psCount.setInt(1, eventId);
                    try (ResultSet rs = psCount.executeQuery()) {
                        if (rs.next()) {
                            currentBooked = rs.getInt(1);
                        }
                    }
                }

                if (capacity > 0 && currentBooked >= capacity) {
                    throw new IllegalStateException("Event is fully booked (" + currentBooked + "/" + capacity + " seats taken)");
                }

                // 3. Insert booking
                long newBookingId = -1;
                try (PreparedStatement psInsert = c.prepareStatement(
                        "INSERT INTO event_bookings (user_id, event_id) VALUES (?,?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    psInsert.setInt(1, userId);
                    psInsert.setInt(2, eventId);
                    psInsert.executeUpdate();
                    try (ResultSet gk = psInsert.getGeneratedKeys()) {
                        if (gk.next()) {
                            newBookingId = gk.getLong(1);
                        }
                    }
                }

                c.commit();
                return newBookingId;
            } catch (Exception ex) {
                c.rollback();
                if (ex instanceof SQLException) throw (SQLException) ex;
                if (ex instanceof RuntimeException) throw (RuntimeException) ex;
                throw new SQLException("Transaction aborted: " + ex.getMessage(), ex);
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    public static List<Map<String, Object>> mine(int userId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE b.user_id=? ORDER BY b.booked_at DESC", userId);
    }

    public static List<Map<String, Object>> forEvent(int eventId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE b.event_id=? ORDER BY b.booked_at ASC", eventId);
    }

    public static Map<String, Object> find(int bookingId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(SELECT + "WHERE b.id=?", bookingId);
        return r.isEmpty() ? null : r.get(0);
    }

    public static final class CancelResult {
        public final boolean cancelled;
        public final Integer promotedUserId;
        public final Long promotedBookingId;
        public final String eventTitle;

        public CancelResult(boolean cancelled, Integer promotedUserId, Long promotedBookingId, String eventTitle) {
            this.cancelled = cancelled;
            this.promotedUserId = promotedUserId;
            this.promotedBookingId = promotedBookingId;
            this.eventTitle = eventTitle;
        }
    }

    public static boolean cancel(int bookingId) throws SQLException {
        return DBUtil.update("DELETE FROM event_bookings WHERE id=?", bookingId) == 1;
    }

    /**
     * Cancels a booking inside a transaction and atomically promotes the earliest waitlisted student
     * (FIFO) into a confirmed seat pass if the event is still OPEN.
     */
    public static CancelResult cancelAndPromoteWaitlist(int bookingId) throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                Integer eventId = null;
                String eventTitle = null;
                String eventStatus = null;
                try (PreparedStatement psFind = c.prepareStatement(
                        "SELECT b.event_id, e.title, e.status FROM event_bookings b " +
                        "JOIN events e ON e.id = b.event_id WHERE b.id=? FOR UPDATE")) {
                    psFind.setInt(1, bookingId);
                    try (ResultSet rs = psFind.executeQuery()) {
                        if (!rs.next()) {
                            c.rollback();
                            return new CancelResult(false, null, null, null);
                        }
                        eventId = rs.getInt("event_id");
                        eventTitle = rs.getString("title");
                        eventStatus = rs.getString("status");
                    }
                }

                int deleted;
                try (PreparedStatement psDel = c.prepareStatement("DELETE FROM event_bookings WHERE id=?")) {
                    psDel.setInt(1, bookingId);
                    deleted = psDel.executeUpdate();
                }
                if (deleted == 0) {
                    c.rollback();
                    return new CancelResult(false, null, null, eventTitle);
                }

                Integer promotedUserId = null;
                Long promotedBookingId = null;
                if ("OPEN".equalsIgnoreCase(eventStatus)) {
                    Integer waitlistId = null;
                    try (PreparedStatement psWl = c.prepareStatement(
                            "SELECT id, user_id FROM event_waitlist WHERE event_id=? ORDER BY joined_at ASC, id ASC LIMIT 1 FOR UPDATE")) {
                        psWl.setInt(1, eventId);
                        try (ResultSet rs = psWl.executeQuery()) {
                            if (rs.next()) {
                                waitlistId = rs.getInt("id");
                                promotedUserId = rs.getInt("user_id");
                            }
                        }
                    }

                    if (waitlistId != null && promotedUserId != null) {
                        try (PreparedStatement psRm = c.prepareStatement("DELETE FROM event_waitlist WHERE id=?")) {
                            psRm.setInt(1, waitlistId);
                            psRm.executeUpdate();
                        }
                        try (PreparedStatement psIns = c.prepareStatement(
                                "INSERT INTO event_bookings (user_id, event_id) VALUES (?,?)",
                                Statement.RETURN_GENERATED_KEYS)) {
                            psIns.setInt(1, promotedUserId);
                            psIns.setInt(2, eventId);
                            psIns.executeUpdate();
                            try (ResultSet gk = psIns.getGeneratedKeys()) {
                                if (gk.next()) {
                                    promotedBookingId = gk.getLong(1);
                                }
                            }
                        }
                    }
                }

                c.commit();
                return new CancelResult(true, promotedUserId, promotedBookingId, eventTitle);
            } catch (Exception ex) {
                c.rollback();
                if (ex instanceof SQLException) throw (SQLException) ex;
                throw new SQLException("Cancel/promote transaction failed: " + ex.getMessage(), ex);
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    public static Integer ownerOf(int bookingId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query("SELECT user_id FROM event_bookings WHERE id=?", bookingId);
        if (r.isEmpty()) return null;
        return ((Number) r.get(0).get("user_id")).intValue();
    }

    public static boolean exists(int userId, int eventId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT id FROM event_bookings WHERE user_id=? AND event_id=?", userId, eventId);
        return !r.isEmpty();
    }
}
