package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * UserDAO — Data Access Object for user accounts and authentication.
 * Layer: DAO (Plain JDBC -> MySQL users table).
 */
public class UserDAO {

    private static final String COLS =
        "id, name, email, roll_no AS rollNo, role, password_hash AS passwordHash, created_at AS createdAt";

    /** Public self-registration: strictly fixes role to 'STUDENT'. */
    public static long create(String name, String email, String rollNo, String passwordHash) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO users (name, email, roll_no, password_hash, role) VALUES (?,?,?,?, 'STUDENT')",
            name, email.trim().toLowerCase(), rollNo.trim(), passwordHash);
    }

    /** Privileged creation (used for initial seed / admin setups). */
    public static long createWithRole(String name, String email, String rollNo, String passwordHash, String role) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO users (name, email, roll_no, password_hash, role) VALUES (?,?,?,?,?)",
            name, email.trim().toLowerCase(), rollNo.trim(), passwordHash, role);
    }

    /** Case-insensitive and whitespace-safe email lookup. */
    public static Map<String, Object> findByEmail(String email) throws SQLException {
        if (email == null || email.trim().isEmpty()) return null;
        String normalized = email.trim().toLowerCase();
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT " + COLS + " FROM users WHERE LOWER(TRIM(email))=? LIMIT 1", normalized);
        return r.isEmpty() ? null : r.get(0);
    }

    public static Map<String, Object> findById(int id) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query("SELECT " + COLS + " FROM users WHERE id=?", id);
        return r.isEmpty() ? null : r.get(0);
    }

    public static List<Map<String, Object>> listAll() throws SQLException {
        return DBUtil.query("SELECT id, name, email, roll_no AS rollNo, role, created_at AS createdAt FROM users ORDER BY id ASC");
    }

    /** Filtered search for Admin User Directory (by name/email/rollNo and optional role). */
    public static List<Map<String, Object>> search(String keyword, String roleFilter) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT id, name, email, roll_no AS rollNo, role, created_at AS createdAt FROM users WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String pat = "%" + keyword.trim().toLowerCase() + "%";
            sql.append("AND (LOWER(name) LIKE ? OR LOWER(email) LIKE ? OR roll_no LIKE ?) ");
            params.add(pat);
            params.add(pat);
            params.add(pat);
        }
        if (roleFilter != null && !roleFilter.trim().isEmpty() && !"ALL".equalsIgnoreCase(roleFilter.trim())) {
            sql.append("AND role=? ");
            params.add(roleFilter.trim().toUpperCase());
        }
        sql.append("ORDER BY id ASC");
        return DBUtil.query(sql.toString(), params.toArray());
    }

    /** Returns id and passwordHash for all users so startup can repair legacy unhashed rows. */
    public static List<Map<String, Object>> listAuthRecords() throws SQLException {
        return DBUtil.query("SELECT id, email, password_hash AS passwordHash FROM users ORDER BY id ASC");
    }

    public static boolean setRole(int userId, String role) throws SQLException {
        return DBUtil.update("UPDATE users SET role=? WHERE id=?", role, userId) == 1;
    }

    public static boolean updatePassword(int userId, String newPasswordHash) throws SQLException {
        return DBUtil.update("UPDATE users SET password_hash=? WHERE id=?", newPasswordHash, userId) == 1;
    }

    public static boolean existsByRollNo(String rollNo) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query("SELECT id FROM users WHERE roll_no=?", rollNo.trim());
        return !r.isEmpty();
    }

    public static int count() throws SQLException {
        List<Map<String, Object>> r = DBUtil.query("SELECT COUNT(*) AS total FROM users");
        return r.isEmpty() ? 0 : ((Number) r.get(0).get("total")).intValue();
    }

    public static int countByRole(String role) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query("SELECT COUNT(*) AS total FROM users WHERE role=?", role);
        return r.isEmpty() ? 0 : ((Number) r.get(0).get("total")).intValue();
    }
}
