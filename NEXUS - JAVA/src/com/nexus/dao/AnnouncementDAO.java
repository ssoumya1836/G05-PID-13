package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * AnnouncementDAO — Campus-wide and Club-level announcements / notice board.
 */
public class AnnouncementDAO {

    private static final String SELECT =
        "SELECT a.id, a.club_id AS clubId, a.author_id AS authorId, a.title, a.message, a.created_at AS createdAt, " +
        "COALESCE(c.name, 'CAMPUS-WIDE') AS scopeName, " +
        "COALESCE(u.name, 'System') AS authorName, COALESCE(u.role, 'ADMIN') AS authorRole " +
        "FROM announcements a " +
        "LEFT JOIN clubs c ON c.id = a.club_id " +
        "LEFT JOIN users u ON u.id = a.author_id ";

    public static long create(Integer clubId, int authorId, String title, String message) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO announcements (club_id, author_id, title, message) VALUES (?,?,?,?)",
            clubId, authorId, title, message);
    }

    public static List<Map<String, Object>> listRecent(int limit) throws SQLException {
        return DBUtil.query(SELECT + "ORDER BY a.created_at DESC, a.id DESC LIMIT ?", limit);
    }

    public static List<Map<String, Object>> listByClub(int clubId, int limit) throws SQLException {
        return DBUtil.query(
            SELECT + "WHERE a.club_id=? ORDER BY a.created_at DESC, a.id DESC LIMIT ?",
            clubId, limit);
    }

    public static boolean delete(int id) throws SQLException {
        return DBUtil.update("DELETE FROM announcements WHERE id=?", id) == 1;
    }
}
