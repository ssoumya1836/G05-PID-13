package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * EventDAO — Data Access Object for campus workshops, hackathons, and activities.
 */
public class EventDAO {

    private static final String SELECT =
        "SELECT e.id, e.title, e.category, e.event_date AS eventDate, e.event_time AS eventTime, " +
        "e.venue, e.capacity, e.description, e.status, e.image_url AS imageUrl, " +
        "e.club_id AS clubId, c.name AS clubName, c.source AS clubSource, c.coordinator_id AS coordinatorId, " +
        "e.created_at AS createdAt, " +
        "(SELECT COUNT(*) FROM event_bookings b WHERE b.event_id = e.id) AS bookedCount " +
        "FROM events e LEFT JOIN clubs c ON c.id = e.club_id ";

    public static List<Map<String, Object>> list(Integer clubId, String status) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (clubId != null) {
            sql.append("AND e.club_id=? ");
            params.add(clubId);
        }
        if (status != null && !status.trim().isEmpty() && !status.equalsIgnoreCase("ALL")) {
            sql.append("AND e.status=? ");
            params.add(status.trim());
        }

        sql.append("ORDER BY e.event_date DESC, e.id DESC");
        return DBUtil.query(sql.toString(), params.toArray());
    }

    public static Map<String, Object> find(int id) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(SELECT + "WHERE e.id=?", id);
        return r.isEmpty() ? null : r.get(0);
    }

    public static List<Map<String, Object>> search(String keyword) throws SQLException {
        String pat = "%" + keyword.trim() + "%";
        return DBUtil.query(
            SELECT + "WHERE e.title LIKE ? OR e.venue LIKE ? OR e.category LIKE ? OR e.description LIKE ? " +
            "ORDER BY e.event_date DESC",
            pat, pat, pat, pat);
    }

    public static long create(Integer clubId, String title, String category,
                              String eventDate, String eventTime,
                              String venue, int capacity,
                              String description, String imageUrl) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO events (club_id, title, category, event_date, event_time, venue, capacity, description, image_url, status) " +
            "VALUES (?,?,?,?,?,?,?,?,?,'OPEN')",
            clubId, title, category, eventDate, eventTime, venue, capacity, description, imageUrl);
    }

    public static boolean update(int id, String title, String category,
                                 String eventDate, String eventTime,
                                 String venue, int capacity,
                                 String description, String imageUrl) throws SQLException {
        return DBUtil.update(
            "UPDATE events SET title=?, category=?, event_date=?, event_time=?, venue=?, capacity=?, description=?, image_url=? " +
            "WHERE id=?",
            title, category, eventDate, eventTime, venue, capacity, description, imageUrl, id) == 1;
    }

    public static boolean setStatus(int id, String status) throws SQLException {
        return DBUtil.update("UPDATE events SET status=? WHERE id=?", status, id) == 1;
    }

    public static boolean delete(int id) throws SQLException {
        return DBUtil.update("DELETE FROM events WHERE id=?", id) == 1;
    }

    public static Integer getClubId(int eventId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query("SELECT club_id FROM events WHERE id=?", eventId);
        if (r.isEmpty()) return null;
        Object v = r.get(0).get("club_id");
        return (v == null) ? null : ((Number) v).intValue();
    }
}
