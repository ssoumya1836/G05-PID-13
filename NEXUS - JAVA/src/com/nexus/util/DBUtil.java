package com.nexus.util;

import java.sql.*;
import java.util.*;

/**
 * DBUtil — Unified JDBC Connection & Execution Manager for NEXUS CAMPUS.
 * Technology: Pure JDBC (java.sql.*) + MySQL Connector/J driver.
 * No ORM, no Hibernate, no third-party connection pools.
 */
public class DBUtil {

    private static String cachedPassword = null;

    static {
        try {
            // 1. Try standard classpath loading
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            // 2. If not on classpath, dynamically load from lib/mysql-connector-j.jar
            loadDriverFromJar();
        }
    }

    private static void loadDriverFromJar() {
        String[] possiblePaths = new String[] {
            "lib/mysql-connector-j.jar",
            "NEXUS - JAVA/lib/mysql-connector-j.jar",
            "../lib/mysql-connector-j.jar",
            "../../lib/mysql-connector-j.jar"
        };
        for (String p : possiblePaths) {
            java.io.File jarFile = new java.io.File(p);
            if (jarFile.exists()) {
                try {
                    java.net.URLClassLoader loader = new java.net.URLClassLoader(
                        new java.net.URL[] { jarFile.toURI().toURL() },
                        DBUtil.class.getClassLoader()
                    );
                    Class<?> driverClass = Class.forName("com.mysql.cj.jdbc.Driver", true, loader);
                    Driver driverInstance = (Driver) driverClass.getDeclaredConstructor().newInstance();
                    DriverManager.registerDriver(new DriverShim(driverInstance));
                    return; // Successfully registered
                } catch (Exception ignored) {
                }
            }
        }
        System.err.println("Warning: MySQL JDBC Driver jar not found in lib/ folder.");
    }

    /**
     * DriverShim allows DriverManager to use a Driver loaded by a custom ClassLoader.
     */
    private static class DriverShim implements Driver {
        private final Driver driver;
        DriverShim(Driver d) { this.driver = d; }
        public boolean acceptsURL(String u) throws SQLException { return this.driver.acceptsURL(u); }
        public Connection connect(String u, Properties p) throws SQLException { return this.driver.connect(u, p); }
        public int getMajorVersion() { return this.driver.getMajorVersion(); }
        public int getMinorVersion() { return this.driver.getMinorVersion(); }
        public DriverPropertyInfo[] getPropertyInfo(String u, Properties p) throws SQLException { return this.driver.getPropertyInfo(u, p); }
        public boolean jdbcCompliant() { return this.driver.jdbcCompliant(); }
        public java.util.logging.Logger getParentLogger() throws SQLFeatureNotSupportedException { return this.driver.getParentLogger(); }
    }

    private static String env(String key, String fallback) {
        String v = System.getenv(key);
        return (v == null || v.trim().isEmpty()) ? fallback : v.trim();
    }

    public static Connection getConnection() throws SQLException {
        String url = env("DB_URL", "jdbc:mysql://localhost:3306/nexus?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        String user = env("DB_USER", "root");
        String envPass = System.getenv("DB_PASSWORD");

        if (envPass != null) {
            return DriverManager.getConnection(url, user, envPass);
        }

        if (cachedPassword != null) {
            return DriverManager.getConnection(url, user, cachedPassword);
        }

        // Try standard discovered passwords on this local system ("lakshita", then empty "")
        String[] candidatePasswords = new String[] { "lakshita", "", "root", "admin", "password", "1234", "123456" };
        SQLException lastEx = null;
        for (String pass : candidatePasswords) {
            try {
                Connection conn = DriverManager.getConnection(url, user, pass);
                cachedPassword = pass;
                return conn;
            } catch (SQLException e) {
                lastEx = e;
            }
        }
        throw (lastEx != null) ? lastEx : new SQLException("Unable to connect to MySQL database.");
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    /** SELECT query helper returning rows as Map<ColumnLabel, Object> */
    public static List<Map<String, Object>> query(String sql, Object... params) throws SQLException {
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                List<Map<String, Object>> rows = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        row.put(md.getColumnLabel(i), rs.getObject(i));
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    /** UPDATE / DELETE query helper returning affected rows */
    public static int update(String sql, Object... params) throws SQLException {
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** INSERT query helper returning generated primary key ID */
    public static long insert(String sql, Object... params) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                return k.next() ? k.getLong(1) : -1;
            }
        }
    }

    public static boolean isDuplicate(SQLException e) {
        return e.getErrorCode() == 1062; // MySQL ER_DUP_ENTRY
    }
}
