package com.nexus.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * SessionContext — Immutable authenticated user session metadata.
 * Passed across CLI portals to enforce role-based and ownership security checks.
 */
public class SessionContext {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String sessionId;
    private final int userId;
    private final String name;
    private final String email;
    private final String rollNo;
    private final Role role;
    private final LocalDateTime loginTime;

    public SessionContext(int userId, String name, String email, String rollNo, Role role) {
        this.sessionId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.rollNo = rollNo;
        this.role = role;
        this.loginTime = LocalDateTime.now();
    }

    public static SessionContext fromUserMap(Map<String, Object> userMap) {
        int id = ((Number) userMap.get("id")).intValue();
        String name = String.valueOf(userMap.get("name"));
        String email = String.valueOf(userMap.get("email"));
        String rollNo = String.valueOf(userMap.get("rollNo"));
        Role role = Role.fromString(String.valueOf(userMap.get("role")));
        return new SessionContext(id, name, email, rollNo, role);
    }

    public String getSessionId() { return sessionId; }
    public int getUserId() { return userId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getRollNo() { return rollNo; }
    public Role getRole() { return role; }
    public String getFormattedLoginTime() { return loginTime.format(FMT); }
}
