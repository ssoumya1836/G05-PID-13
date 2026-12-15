package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * WaitlistDAO — Manages FIFO event waitlists when events reach capacity.
 */
public class WaitlistDAO {

    private static final String SELECT =
        "SELECT w.id, w.joined_at AS joinedAt, w.user_id AS userId, w.event_id AS eventId, " +
        "u.name AS userName, u.email AS userEmail, u.roll_no AS rollNo, " +
        "e.title AS eventTitle, e.event_date AS eventDate, e.venue, e.status AS eventStatus " +
        "FROM event_waitlist w " +
        "JOIN users u ON u.id = w.user_id " +
        "JOIN events e ON e.id = w.event_id ";

    public static long join(int userId, int eventId) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO event_waitlist (user_id, event_id) VALUES (?,?)",
            userId, eventId);
    }

    public static boolean leave(int userId, int eventId) throws SQLException {
        return DBUtil.update(
            "DELETE FROM event_waitlist WHERE user_id=? AND event_id=?",
            userId, eventId) > 0;
    }

    public static boolean isWaitlisted(int userId, int eventId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT id FROM event_waitlist WHERE user_id=? AND event_id=?", userId, eventId);
        return !r.isEmpty();
    }

    public static List<Map<String, Object>> listByUser(int userId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE w.user_id=? ORDER BY w.joined_at ASC", userId);
    }

    public static List<Map<String, Object>> listByEvent(int eventId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE w.event_id=? ORDER BY w.joined_at ASC, w.id ASC", eventId);
    }

    public static int countForEvent(int eventId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT COUNT(*) AS cnt FROM event_waitlist WHERE event_id=?", eventId);
        return r.isEmpty() ? 0 : ((Number) r.get(0).get("cnt")).intValue();
    }
}
