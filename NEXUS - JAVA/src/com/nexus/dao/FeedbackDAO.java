package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * FeedbackDAO — Manages student ratings (1-5 stars) and reviews for events.
 */
public class FeedbackDAO {

    private static final String SELECT =
        "SELECT f.id, f.rating, f.comment, f.created_at AS createdAt, " +
        "u.id AS userId, u.name AS userName, u.roll_no AS rollNo, " +
        "e.id AS eventId, e.title AS eventTitle " +
        "FROM event_feedback f " +
        "JOIN users u ON u.id = f.user_id " +
        "JOIN events e ON e.id = f.event_id ";

    public static void submit(int userId, int eventId, int rating, String comment) throws SQLException {
        DBUtil.update(
            "INSERT INTO event_feedback (user_id, event_id, rating, comment) VALUES (?,?,?,?) " +
            "ON DUPLICATE KEY UPDATE rating=VALUES(rating), comment=VALUES(comment), created_at=CURRENT_TIMESTAMP",
            userId, eventId, rating, comment);
    }

    public static List<Map<String, Object>> listForEvent(int eventId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE f.event_id=? ORDER BY f.created_at DESC", eventId);
    }

    public static List<Map<String, Object>> listByUser(int userId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE f.user_id=? ORDER BY f.created_at DESC", userId);
    }

    public static Map<String, Object> getEventRatingSummary(int eventId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT COUNT(*) AS reviewCount, COALESCE(ROUND(AVG(rating), 2), 0) AS avgRating " +
            "FROM event_feedback WHERE event_id=?", eventId);
        return r.isEmpty() ? Map.of("reviewCount", 0, "avgRating", 0.0) : r.get(0);
    }

    public static List<Map<String, Object>> topRatedEvents(int limit) throws SQLException {
        return DBUtil.query(
            "SELECT e.id AS eventId, e.title AS eventTitle, COALESCE(c.name, 'Campus-Wide') AS clubName, " +
            "COUNT(f.id) AS reviewCount, ROUND(AVG(f.rating), 2) AS avgRating " +
            "FROM events e " +
            "LEFT JOIN clubs c ON c.id = e.club_id " +
            "JOIN event_feedback f ON f.event_id = e.id " +
            "GROUP BY e.id, e.title, c.name " +
            "ORDER BY avgRating DESC, reviewCount DESC LIMIT ?", limit);
    }
}
