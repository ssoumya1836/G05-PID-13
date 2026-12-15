package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * ReportDAO — Analytical & Statistical Reporting Engine for Administrators (Member 4).
 * Pure JDBC aggregation queries over users, clubs, club_members, events, event_bookings, and attendance.
 */
public class ReportDAO {

    public static Map<String, Object> dashboardStats() throws SQLException {
        Map<String, Object> stats = new LinkedHashMap<>();

        // User statistics
        List<Map<String, Object>> uStats = DBUtil.query(
            "SELECT COUNT(*) AS totalUsers, " +
            "SUM(role='STUDENT') AS totalStudents, " +
            "SUM(role='COORDINATOR') AS totalCoordinators, " +
            "SUM(role='ADMIN') AS totalAdmins " +
            "FROM users");
        if (!uStats.isEmpty()) stats.putAll(uStats.get(0));

        // Club statistics
        List<Map<String, Object>> cStats = DBUtil.query(
            "SELECT COUNT(*) AS totalClubs, " +
            "SUM(source='OSA') AS osaClubs, " +
            "SUM(source='OSL') AS oslClubs " +
            "FROM clubs");
        if (!cStats.isEmpty()) stats.putAll(cStats.get(0));

        // Event statistics
        List<Map<String, Object>> eStats = DBUtil.query(
            "SELECT COUNT(*) AS totalEvents, " +
            "SUM(status='OPEN') AS openEvents, " +
            "SUM(status='DONE') AS doneEvents, " +
            "SUM(status='CANCELLED') AS cancelledEvents " +
            "FROM events");
        if (!eStats.isEmpty()) stats.putAll(eStats.get(0));

        // Booking statistics
        List<Map<String, Object>> bStats = DBUtil.query(
            "SELECT COUNT(*) AS totalBookings FROM event_bookings");
        if (!bStats.isEmpty()) stats.putAll(bStats.get(0));

        // Attendance statistics
        List<Map<String, Object>> aStats = DBUtil.query(
            "SELECT COUNT(*) AS totalMarked, " +
            "SUM(status='PRESENT') AS totalPresent, " +
            "SUM(status='ABSENT') AS totalAbsent " +
            "FROM attendance");
        if (!aStats.isEmpty()) stats.putAll(aStats.get(0));

        // Membership statistics
        List<Map<String, Object>> mStats = DBUtil.query(
            "SELECT COUNT(*) AS totalMemberships, " +
            "SUM(status='PENDING') AS pendingMemberships, " +
            "SUM(status='APPROVED') AS approvedMemberships, " +
            "SUM(status='REJECTED') AS rejectedMemberships " +
            "FROM club_members");
        if (!mStats.isEmpty()) stats.putAll(mStats.get(0));

        return stats;
    }

    public static List<Map<String, Object>> topClubsByMembers(int limit) throws SQLException {
        return DBUtil.query(
            "SELECT c.id, c.name, c.category, c.source, " +
            "COUNT(m.id) AS memberCount " +
            "FROM clubs c " +
            "LEFT JOIN club_members m ON m.club_id = c.id AND m.status='APPROVED' " +
            "GROUP BY c.id, c.name, c.category, c.source " +
            "ORDER BY memberCount DESC, c.name ASC LIMIT ?", limit);
    }

    public static List<Map<String, Object>> topEventsByBookings(int limit) throws SQLException {
        return DBUtil.query(
            "SELECT e.id, e.title, e.event_date AS eventDate, e.venue, e.capacity, e.status, " +
            "c.name AS clubName, " +
            "COUNT(b.id) AS bookingCount " +
            "FROM events e " +
            "LEFT JOIN clubs c ON c.id = e.club_id " +
            "LEFT JOIN event_bookings b ON b.event_id = e.id " +
            "GROUP BY e.id, e.title, e.event_date, e.venue, e.capacity, e.status, c.name " +
            "ORDER BY bookingCount DESC, e.event_date DESC LIMIT ?", limit);
    }

    public static List<Map<String, Object>> monthlyRegistrationTrend() throws SQLException {
        return DBUtil.query(
            "SELECT DATE_FORMAT(created_at, '%Y-%m') AS month, COUNT(*) AS count " +
            "FROM users " +
            "GROUP BY month ORDER BY month DESC LIMIT 12");
    }

    public static List<Map<String, Object>> attendanceSummary(Integer clubId) throws SQLException {
        return AttendanceDAO.summaryByEvent(clubId);
    }

    public static List<Map<String, Object>> clubMembershipBreakdown() throws SQLException {
        return DBUtil.query(
            "SELECT c.id, c.name, c.source, " +
            "SUM(m.status='PENDING') AS pending, " +
            "SUM(m.status='APPROVED') AS approved, " +
            "SUM(m.status='REJECTED') AS rejected, " +
            "COUNT(m.id) AS totalRequests " +
            "FROM clubs c " +
            "LEFT JOIN club_members m ON m.club_id = c.id " +
            "GROUP BY c.id, c.name, c.source " +
            "HAVING totalRequests > 0 " +
            "ORDER BY totalRequests DESC LIMIT 15");
    }
}
