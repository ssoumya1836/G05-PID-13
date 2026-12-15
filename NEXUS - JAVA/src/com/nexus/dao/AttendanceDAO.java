package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * AttendanceDAO — Gate Check-in & Attendance Verification (Member 3 & 4).
 * Enforces one attendance record per booking with safe UPSERT re-marking.
 */
public class AttendanceDAO {

    private static final String SELECT =
        "SELECT a.id, a.status AS attendanceStatus, a.marked_at AS markedAt, " +
        "b.id AS bookingId, b.booked_at AS bookedAt, " +
        "u.id AS userId, u.name AS userName, u.email AS userEmail, u.roll_no AS rollNo, " +
        "e.id AS eventId, e.title AS eventTitle, e.event_date AS eventDate " +
        "FROM attendance a " +
        "JOIN event_bookings b ON b.id = a.booking_id " +
        "JOIN users u ON u.id = b.user_id " +
        "JOIN events e ON e.id = b.event_id ";

    /**
     * Mark attendance for a booking (PRESENT or ABSENT).
     * Uses MySQL ON DUPLICATE KEY UPDATE so coordinator can update or correct mistakes.
     */
    public static void mark(int bookingId, String status) throws SQLException {
        DBUtil.update(
            "INSERT INTO attendance (booking_id, status) VALUES (?,?) " +
            "ON DUPLICATE KEY UPDATE status=?, marked_at=CURRENT_TIMESTAMP",
            bookingId, status, status);
    }

    public static List<Map<String, Object>> forEvent(int eventId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE e.id=? ORDER BY u.name ASC", eventId);
    }

    public static Map<String, Object> findByBooking(int bookingId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(SELECT + "WHERE a.booking_id=?", bookingId);
        return r.isEmpty() ? null : r.get(0);
    }

    /**
     * Event Attendance summary (total registered, present, absent, attendance percentage).
     */
    public static List<Map<String, Object>> summaryByEvent(Integer clubId) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT e.id AS eventId, e.title AS eventTitle, e.event_date AS eventDate, e.status AS eventStatus, " +
            "c.name AS clubName, " +
            "COUNT(b.id) AS totalBookings, " +
            "SUM(CASE WHEN a.status='PRESENT' THEN 1 ELSE 0 END) AS presentCount, " +
            "SUM(CASE WHEN a.status='ABSENT'  THEN 1 ELSE 0 END) AS absentCount " +
            "FROM events e " +
            "LEFT JOIN clubs c ON c.id = e.club_id " +
            "LEFT JOIN event_bookings b ON b.event_id = e.id " +
            "LEFT JOIN attendance a ON a.booking_id = b.id ");
        if (clubId != null) {
            sql.append("WHERE e.club_id=? ");
        }
        sql.append("GROUP BY e.id, e.title, e.event_date, e.status, c.name ORDER BY e.event_date DESC");
        return (clubId != null) ? DBUtil.query(sql.toString(), clubId) : DBUtil.query(sql.toString());
    }
}
