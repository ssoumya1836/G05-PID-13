package com.nexus.dao;

import com.nexus.util.DBUtil;
import java.sql.SQLException;
import java.util.*;

/**
 * ClubDAO — Data Access Object for Chitkara University student clubs.
 * Supports public browsing, searching, category filters, Head of Club metadata, and administrative CRUD.
 */
public class ClubDAO {

    private static final String BASE_SELECT =
        "SELECT c.id, c.name, c.category, c.description, c.source, c.image_url AS imageUrl, " +
        "c.coordinator_id AS coordinatorId, c.head_name AS headName, c.head_info AS headInfo, " +
        "u.name AS coordinatorName, u.email AS coordinatorEmail, " +
        "(SELECT COUNT(*) FROM club_members m WHERE m.club_id=c.id AND m.status='APPROVED') AS memberCount, " +
        "(SELECT COUNT(*) FROM club_members m WHERE m.club_id=c.id AND m.status='PENDING') AS pendingCount, " +
        "(SELECT COUNT(*) FROM events e WHERE e.club_id=c.id) AS eventCount " +
        "FROM clubs c LEFT JOIN users u ON u.id = c.coordinator_id ";

    // Display all clubs in ascending ID order
    public static List<Map<String, Object>> list() throws SQLException {
        return DBUtil.query(BASE_SELECT + "ORDER BY c.id ASC");
    }

    public static Map<String, Object> find(int id) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(BASE_SELECT + "WHERE c.id=?", id);
        return r.isEmpty() ? null : r.get(0);
    }

    // Search clubs and display results in ascending ID order
    public static List<Map<String, Object>> search(String keyword, String source, String category) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (c.name LIKE ? OR c.description LIKE ? OR c.category LIKE ? OR c.head_name LIKE ?) ");
            String pat = "%" + keyword.trim() + "%";
            params.add(pat);
            params.add(pat);
            params.add(pat);
            params.add(pat);
        }

        if (source != null && !source.trim().isEmpty() && !source.equalsIgnoreCase("ALL")) {
            sql.append("AND c.source = ? ");
            params.add(source.trim());
        }

        if (category != null && !category.trim().isEmpty() && !category.equalsIgnoreCase("ALL")) {
            sql.append("AND c.category LIKE ? ");
            params.add("%" + category.trim() + "%");
        }

        sql.append("ORDER BY c.id ASC");
        return DBUtil.query(sql.toString(), params.toArray());
    }

    public static Integer coordinatorOf(int clubId) throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT coordinator_id FROM clubs WHERE id=?", clubId);
        if (r.isEmpty()) return null;
        Object v = r.get(0).get("coordinator_id");
        return (v == null) ? null : ((Number) v).intValue();
    }

    public static List<Map<String, Object>> listByCoordinator(int coordinatorUserId) throws SQLException {
        return DBUtil.query(
            BASE_SELECT + "WHERE c.coordinator_id=? ORDER BY c.id ASC",
            coordinatorUserId);
    }

    public static long create(String name, String category, String description,
                              String source, String imageUrl, Integer coordinatorId,
                              String headName, String headInfo) throws SQLException {
        return DBUtil.insert(
            "INSERT INTO clubs (name, category, description, source, image_url, coordinator_id, head_name, head_info) VALUES (?,?,?,?,?,?,?,?)",
            name, category, description, source, imageUrl, coordinatorId, headName, headInfo);
    }

    public static long create(String name, String category, String description,
                              String source, String imageUrl, Integer coordinatorId) throws SQLException {
        return create(name, category, description, source, imageUrl, coordinatorId, null, null);
    }

    public static boolean update(int id, String name, String category, String description,
                                 String source, String imageUrl, Integer coordinatorId,
                                 String headName, String headInfo) throws SQLException {
        return DBUtil.update(
            "UPDATE clubs SET name=?, category=?, description=?, source=?, image_url=?, coordinator_id=?, head_name=?, head_info=? WHERE id=?",
            name, category, description, source, imageUrl, coordinatorId, headName, headInfo, id) == 1;
    }

    public static boolean update(int id, String name, String category, String description,
                                 String source, String imageUrl, Integer coordinatorId) throws SQLException {
        return DBUtil.update(
            "UPDATE clubs SET name=?, category=?, description=?, source=?, image_url=?, coordinator_id=? WHERE id=?",
            name, category, description, source, imageUrl, coordinatorId, id) == 1;
    }

    public static boolean assignCoordinator(int clubId, Integer coordinatorId) throws SQLException {
        return DBUtil.update(
            "UPDATE clubs SET coordinator_id=? WHERE id=?",
            coordinatorId, clubId) == 1;
    }

    /** Assigns a club head account along with Head Name and Head Info. */
    public static boolean assignHead(int clubId, Integer coordinatorId, String headName, String headInfo) throws SQLException {
        return DBUtil.update(
            "UPDATE clubs SET coordinator_id=?, head_name=?, head_info=? WHERE id=?",
            coordinatorId, headName, headInfo, clubId) == 1;
    }

    /** Updates Head Name and Head Info without changing the assigned user ID. */
    public static boolean updateHeadInfo(int clubId, String headName, String headInfo) throws SQLException {
        return DBUtil.update(
            "UPDATE clubs SET head_name=?, head_info=? WHERE id=?",
            headName, headInfo, clubId) == 1;
    }

    public static boolean delete(int id) throws SQLException {
        return DBUtil.update("DELETE FROM clubs WHERE id=?", id) == 1;
    }

    public static List<String> listCategories() throws SQLException {
        List<Map<String, Object>> r = DBUtil.query(
            "SELECT DISTINCT category FROM clubs WHERE category IS NOT NULL AND category != '' ORDER BY category");
        List<String> list = new ArrayList<>();
        for (Map<String, Object> row : r) {
            list.add((String) row.get("category"));
        }
        return list;
    }
}
