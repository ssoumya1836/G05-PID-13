package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * MembershipDAO — Data Access Object for club join requests and roster.
 */
public class MembershipDAO {

    private static final String SELECT =
        "SELECT m.id, m.status, m.requested_at AS requestedAt, " +
        "u.id AS userId, u.name AS userName, u.email AS userEmail, u.roll_no AS rollNo, " +
        "c.id AS clubId, c.name AS clubName, c.source AS clubSource, c.coordinator_id AS coordinatorId " +
        "FROM club_members m " +
        "JOIN users u ON u.id = m.user_id " +
        "JOIN clubs c ON c.id = m.club_id ";

    public static long request(int userId, int clubId) throws SQLException {
        return DBUtil.insert("INSERT INTO club_members (user_id, club_id, status) VALUES (?,?, 'PENDING')", userId, clubId);
    }

    public static List<Map<String, Object>> mine(int userId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE m.user_id=? ORDER BY m.requested_at DESC", userId);
    }

    public static List<Map<String, Object>> pending(boolean isAdmin, int coordinatorUserId) throws SQLException {
        if (isAdmin) {
            return DBUtil.query(SELECT + "WHERE m.status='PENDING' ORDER BY m.requested_at ASC");
        }
        return DBUtil.query(SELECT + "WHERE m.status='PENDING' AND c.coordinator_id=? ORDER BY m.requested_at ASC", coordinatorUserId);
    }

    public static List<Map<String, Object>> listPendingByClub(int clubId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE m.club_id=? AND m.status='PENDING' ORDER BY m.requested_at ASC", clubId);
    }

    public static Map<String, Object> find(int id) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(SELECT + "WHERE m.id=?", id);
        return r.isEmpty() ? null : r.get(0);
    }

    public static boolean setStatus(int id, String status) throws SQLException {
        return DBUtil.update("UPDATE club_members SET status=? WHERE id=?", status, id) == 1;
    }

    /** Bulk-approves all pending membership requests for a specific club. */
    public static int approveAllPendingForClub(int clubId) throws SQLException {
        return DBUtil.update(
            "UPDATE club_members SET status='APPROVED' WHERE club_id=? AND status='PENDING'",
            clubId);
    }

    /** Removes an approved member from a club roster. */
    public static boolean removeMember(int clubId, int userId) throws SQLException {
        return DBUtil.update(
            "DELETE FROM club_members WHERE club_id=? AND user_id=?",
            clubId, userId) > 0;
    }

    public static List<Map<String, Object>> listApprovedMembers(int clubId) throws SQLException {
        return DBUtil.query(SELECT + "WHERE m.club_id=? AND m.status='APPROVED' ORDER BY u.name ASC", clubId);
    }

    public static boolean isMember(int userId, int clubId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT status FROM club_members WHERE user_id=? AND club_id=?", userId, clubId);
        return !r.isEmpty() && "APPROVED".equals(r.get(0).get("status"));
    }

    /** Allows a student to withdraw their own still-PENDING membership request. */
    public static boolean withdrawPending(int requestId, int userId) throws SQLException {
        return DBUtil.update(
            "DELETE FROM club_members WHERE id=? AND user_id=? AND status='PENDING'",
            requestId, userId) == 1;
    }
}
