package com.nexus;

import com.nexus.cli.*;
import com.nexus.dao.*;
import com.nexus.exception.AuthorizationException;
import com.nexus.model.Role;
import com.nexus.model.SessionContext;
import com.nexus.security.SecurityService;
import com.nexus.util.AuditLogger;
import com.nexus.util.DBUtil;
import com.nexus.util.DatabaseBootstrap;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

/**
 * NexusCampusApp — Command Line Interface Main Application.
 * System: NEXUS CAMPUS (Campus Event & Student Activities System)
 *
 * Requirements & Architecture:
 *   - Plain Java (JDK 17)
 *   - Pure JDBC API (java.sql.*) + File I/O Persistence
 *   - Official MySQL Connector/J driver (the only external runtime dependency)
 *   - NO Tomcat, NO Java Servlets, NO Spring Boot, NO Hibernate, NO Frontend web servers.
 */
public class NexusCampusApp {

    public static void main(String[] args) {
        ConsoleUtil.banner();

        // 1. Verify Database Connection
        try (Connection c = DBUtil.getConnection()) {
            ConsoleUtil.success("Connected to MySQL Database: " + c.getCatalog() + " (" + c.getMetaData().getURL() + ")");
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to connect to MySQL database.");
            System.out.println("  Details: " + e.getMessage());
            System.out.println("  Please check that MySQL Server 8.0 is running and DB_URL/DB_USER/DB_PASSWORD are set.");
            System.out.println("  Example: $env:DB_PASSWORD=\"lakshita\"");
            return;
        }

        // 2. Migrate schema, repair unhashed passwords, provision Club Heads & demo accounts
        DatabaseBootstrap.initialize();

        // 3. Main Application Loop
        while (true) {
            ConsoleUtil.section("NEXUS CAMPUS — Main Menu");
            System.out.println("  1. Sign In to Your Account (Student / Club Head Coordinator / Admin)");
            System.out.println("  2. Register as a New Student");
            System.out.println("  3. Public Directory: Explore Chitkara Clubs & Club Heads");
            System.out.println("  4. Public Calendar: Browse Campus Events & Ratings");
            System.out.println("  5. Campus Notice Board: Latest Announcements");
            System.out.println("  6. System Architecture & Syllabus Specification");
            System.out.println("  0. Exit NEXUS CAMPUS");

            int choice = ConsoleUtil.readInt("Select option", 0, 6);
            switch (choice) {
                case 1 -> handleLogin();
                case 2 -> AuthCLI.register();
                case 3 -> publicClubs();
                case 4 -> publicEvents();
                case 5 -> publicAnnouncements();
                case 6 -> showArchitectureInfo();
                case 0 -> {
                    ConsoleUtil.info("Thank you for using NEXUS CAMPUS. Goodbye!");
                    System.exit(0);
                }
            }
            ConsoleUtil.pause();
        }
    }

    private static void handleLogin() {
        SessionContext session = AuthCLI.login();
        if (session == null) return;

        try {
            switch (session.getRole()) {
                case ADMIN -> {
                    SecurityService.requireRole(session, Role.ADMIN);
                    AdminCLI.showMenu(session);
                }
                case COORDINATOR -> {
                    SecurityService.requireRole(session, Role.COORDINATOR);
                    CoordinatorCLI.showMenu(session);
                }
                case STUDENT -> {
                    SecurityService.requireRole(session, Role.STUDENT);
                    StudentCLI.showMenu(session);
                }
            }
            AuditLogger.log("INFO", session.getEmail(), "LOGOUT", "Session=" + session.getSessionId());
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        }
    }

    private static void publicClubs() {
        ConsoleUtil.section("Chitkara University Clubs & Heads Directory (Public View)");
        try {
            List<Map<String, Object>> clubs = ClubDAO.list();
            ConsoleUtil.printClubsTable(clubs, false);
            ConsoleUtil.info("Total Clubs: " + clubs.size() + " across Office of Student Affairs (OSA) & Student Life (OSL).");
            int inspectId = ConsoleUtil.readInt("Enter Club ID to view Head of Club info & details (0 to skip)", 0, 99999);
            if (inspectId > 0) {
                Map<String, Object> club = ClubDAO.find(inspectId);
                if (club == null) {
                    ConsoleUtil.error("Club #" + inspectId + " not found.");
                } else {
                    ConsoleUtil.printClubDetails(club);
                }
            }
            ConsoleUtil.info("To join a club, please sign in with your student account.");
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load clubs: " + e.getMessage());
        }
    }

    private static void publicEvents() {
        ConsoleUtil.section("Upcoming Campus Events & Workshops (Public View)");
        try {
            List<Map<String, Object>> events = EventDAO.list(null, "OPEN");
            ConsoleUtil.printEventsTable(events, true);
            int inspectId = ConsoleUtil.readInt("Enter Event ID to view ratings & reviews (0 to skip)", 0, 99999);
            if (inspectId > 0) {
                Map<String, Object> ev = EventDAO.find(inspectId);
                if (ev == null) {
                    ConsoleUtil.error("Event #" + inspectId + " not found.");
                } else {
                    Map<String, Object> summary = FeedbackDAO.getEventRatingSummary(inspectId);
                    System.out.println("Event        : " + ev.get("title"));
                    System.out.println("Average Rate : " + summary.get("avgRating") + "/5.0 (" + summary.get("reviewCount") + " reviews)");
                    List<Map<String, Object>> reviews = FeedbackDAO.listForEvent(inspectId);
                    for (Map<String, Object> r : reviews) {
                        System.out.println("  [" + r.get("rating") + "/5] " + r.get("userName") + ": " + r.get("comment"));
                    }
                }
            }
            ConsoleUtil.info("Sign in to reserve your seat pass or join a waitlist!");
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load events: " + e.getMessage());
        }
    }

    private static void publicAnnouncements() {
        ConsoleUtil.section("Campus & Club Notice Board");
        try {
            ConsoleUtil.printAnnouncements(AnnouncementDAO.listRecent(15));
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load announcements: " + e.getMessage());
        }
    }

    private static void showArchitectureInfo() {
        ConsoleUtil.section("NEXUS CAMPUS — System Architecture & Technology Stack");
        System.out.println("  Core Technology Stack & Architecture Implementation:");
        System.out.println("    - Language: Java Standard Edition (JDK 17)");
        System.out.println("    - Package Layers: cli | service | security | dao | model | exception | util | test");
        System.out.println("    - Database Connectivity: Pure JDBC API (java.sql.DriverManager, Connection, PreparedStatement)");
        System.out.println("    - Database Engine: MySQL Relational Database (InnoDB, Foreign Key Constraints, Row Locks)");
        System.out.println("    - Security: PBKDF2WithHmacSHA256, RBAC SessionContext, Ownership Checks, Brute-Force Lockout");
        System.out.println("    - Features: Club Heads & Approvals, FIFO Event Waitlist Auto-Promotion, Ratings, Notice Board");
        System.out.println("    - Collections & Streams: List<T>, Map<K,V>, ConcurrentHashMap, Stream API (filter, map, groupingBy)");
        System.out.println("    - File Persistence: NIO BufferedWriter/BufferedReader (Audit Logs, CSV Rosters, Ticket Passes)");
        System.out.println("    - Concurrency: ExecutorService parallel report export, synchronized audit logging, JDBC FOR UPDATE");
        System.out.println("    - Interface: Terminal Command Line Interface (ANSI Color Formatting, Auto-Fit ASCII Tables)");
        System.out.println("    - Web Frameworks: None (Zero Servlets, Zero Tomcat, Zero Spring Boot, Zero ORM/Hibernate)");
    }
}
