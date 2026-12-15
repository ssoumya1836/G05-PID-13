package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * NotificationDAO — In-app student notifications for membership approvals, waitlist promotions & event updates.
 */
public class NotificationDAO {

    public static long push(int userId, String message) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO notifications (user_id, message, is_read) VALUES (?,?, FALSE)",
            userId, message);
    }

    public static List<Map<String, Object>> listForUser(int userId, boolean onlyUnread) throws SQLException {
        String sql = "SELECT id, message, is_read AS isRead, created_at AS createdAt " +
            "FROM notifications WHERE user_id=? " +
            (onlyUnread ? "AND is_read=FALSE " : "") +
            "ORDER BY created_at DESC, id DESC LIMIT 50";
        return DBUtil.query(sql, userId);
    }

    public static int countUnread(int userId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT COUNT(*) AS cnt FROM notifications WHERE user_id=? AND is_read=FALSE", userId);
        return r.isEmpty() ? 0 : ((Number) r.get(0).get("cnt")).intValue();
    }

    public static int markAllRead(int userId) throws SQLException {
        return DBUtil.update("UPDATE notifications SET is_read=TRUE WHERE user_id=? AND is_read=FALSE", userId);
    }
}
