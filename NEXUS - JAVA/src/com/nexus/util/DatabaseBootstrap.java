package com.nexus.util;

import com.nexus.dao.UserDAO;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/**
 * DatabaseBootstrap — Idempotent schema migration, legacy password hash repair,
 * role-restricted default accounts, and Club Head provisioning for every club.
 */
public final class DatabaseBootstrap {

    private static final String[] HEAD_FIRST_NAMES = {
        "Aarav", "Ananya", "Vivaan", "Diya", "Aditya", "Ishita", "Kabir", "Meera",
        "Rohan", "Sanya", "Arjun", "Kritika", "Devansh", "Nandini", "Pranav", "Rhea",
        "Harsh", "Simran", "Karan", "Tanya", "Nikhil", "Pooja", "Siddharth", "Gargi",
        "Yash", "Bhavya", "Manav", "Shreya", "Varun", "Aditi", "Rahul", "Kavya"
    };

    private static final String[] HEAD_LAST_NAMES = {
        "Sharma", "Verma", "Kapoor", "Mehta", "Gill", "Bansal", "Joshi", "Malhotra",
        "Singh", "Aggarwal", "Khanna", "Bhatia", "Goyal", "Chawla", "Sethi", "Nair",
        "Rana", "Sood", "Tiwari", "Patel", "Gupta", "Mittal", "Arora", "Kaur"
    };

    private static final String[] PROGRAMS = {
        "B.E. CSE (3rd Year)", "B.E. CSE (4th Year)", "B.Tech AI & ML (3rd Year)",
        "BBA (3rd Year)", "B.Des (3rd Year)", "B.E. ECE (4th Year)", "BCA (3rd Year)"
    };

    private DatabaseBootstrap() {}

    public static void initialize() {
        try {
            migrateSchema();
            repairUnhashedPasswords();
            seedCoreClubs();

            // Strictly 1 ADMIN account for site-wide administration
            int adminId = ensureAccount(
                "Campus Administrator", "admin@chitkara.edu.in", "1000000001", "Admin@123", "ADMIN");

            // Dedicated Coordinator & Legacy Demo Coordinator accounts
            int chiefCoordId = ensureAccount(
                "Campus Coordinator", "coordinator@chitkara.edu.in", "2210990000", "Coord@123", "COORDINATOR");
            int dhwaniLeadId = ensureAccount(
                "Aarav Mehta", "dhwani.lead@chitkara.edu.in", "2210990001", "Coord@123", "COORDINATOR");
            int chillLeadId = ensureAccount(
                "Riya Kapoor", "chill.lead@chitkara.edu.in", "2210990002", "Coord@123", "COORDINATOR");

            // Demo Student accounts
            ensureAccount("Lakshita Sharma", "lakshita@chitkara.edu.in", "2310990001", "Student@123", "STUDENT");
            int rohitId = ensureAccount("Rohit Verma", "rohit@chitkara.edu.in", "2310990002", "Student@123", "STUDENT");

            // Provision Head of Club (Name, Info, and Coordinator login) for EVERY club
            provisionAllClubHeads(chiefCoordId, dhwaniLeadId, chillLeadId);

            // Ensure each club has baseline approved members & sample pending/event/announcement data
            ensureBaselineMembersAndContent(adminId, rohitId);
        } catch (Exception e) {
            System.err.println("[WARNING] Database bootstrap encountered an issue: " + e.getMessage());
        }
    }

    private static void migrateSchema() throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            DatabaseMetaData md = c.getMetaData();
            String catalog = c.getCatalog();

            if (!columnExists(md, catalog, "clubs", "head_name")) {
                DBUtil.update("ALTER TABLE clubs ADD COLUMN head_name VARCHAR(120) NULL");
            }
            if (!columnExists(md, catalog, "clubs", "head_info")) {
                DBUtil.update("ALTER TABLE clubs ADD COLUMN head_info VARCHAR(500) NULL");
            }
        }

        DBUtil.update(
            "CREATE TABLE IF NOT EXISTS event_waitlist (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "user_id INT NOT NULL, " +
            "event_id INT NOT NULL, " +
            "joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "UNIQUE KEY uq_waitlist_user_event (user_id, event_id), " +
            "INDEX idx_waitlist_event (event_id, joined_at), " +
            "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, " +
            "FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        DBUtil.update(
            "CREATE TABLE IF NOT EXISTS event_feedback (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "user_id INT NOT NULL, " +
            "event_id INT NOT NULL, " +
            "rating TINYINT NOT NULL, " +
            "comment VARCHAR(500), " +
            "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, " +
            "UNIQUE KEY uq_feedback_user_event (user_id, event_id), " +
            "INDEX idx_feedback_event (event_id), " +
            "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, " +
            "FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        DBUtil.update(
            "CREATE TABLE IF NOT EXISTS announcements (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "club_id INT NULL, " +
            "author_id INT NULL, " +
            "title VARCHAR(150) NOT NULL, " +
            "message TEXT NOT NULL, " +
            "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "INDEX idx_ann_club (club_id), " +
            "INDEX idx_ann_created (created_at), " +
            "FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE, " +
            "FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE SET NULL" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        DBUtil.update(
            "CREATE TABLE IF NOT EXISTS notifications (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "user_id INT NOT NULL, " +
            "message VARCHAR(500) NOT NULL, " +
            "is_read BOOLEAN NOT NULL DEFAULT FALSE, " +
            "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "INDEX idx_notif_user_read (user_id, is_read), " +
            "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    private static boolean columnExists(DatabaseMetaData md, String catalog, String table, String column)
            throws SQLException {
        try (ResultSet rs = md.getColumns(catalog, null, table, column)) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = md.getColumns(catalog, null, table.toUpperCase(), column.toUpperCase())) {
            return rs.next();
        }
    }

    /**
     * Repairs any legacy or SQL-seeded user rows that have plaintext or malformed password_hash
     * so valid email + password login never fails on PBKDF2 verification.
     */
    private static void repairUnhashedPasswords() throws SQLException {
        List<Map<String, Object>> rows = UserDAO.listAuthRecords();
        String cachedDefaultStudentHash = null;

        for (Map<String, Object> r : rows) {
            int uid = ((Number) r.get("id")).intValue();
            String stored = r.get("passwordHash") != null ? String.valueOf(r.get("passwordHash")).trim() : "";
            if (!PasswordUtil.isValidFormat(stored)) {
                String rawPass = stored.isEmpty() ? "Student@123" : stored;
                String newHash;
                if ("Student@123".equals(rawPass)) {
                    if (cachedDefaultStudentHash == null) {
                        cachedDefaultStudentHash = PasswordUtil.hash("Student@123");
                    }
                    newHash = cachedDefaultStudentHash;
                } else {
                    newHash = PasswordUtil.hash(rawPass);
                }
                UserDAO.updatePassword(uid, newHash);
            }
        }
    }

    private static void seedCoreClubs() throws SQLException {
        String[][] clubsData = new String[][] {
            {"C2S2 DHWANI CLUB", "Music & Vocal", "Soulful musical performances and band collaborations.", "OSA"},
            {"C2S2 THE BHANGRA REGIMENT CLUB", "Punjab Folk Dance", "Preserving Punjab's rich folk culture through energetic Bhangra.", "OSA"},
            {"C2S2 CUSTODY CLUB", "Hip Hop & Urban Dance", "Urban street dance, freestyle battles, breaking, and choreography.", "OSA"},
            {"C2S2 NATRAJ CLUB", "Classical Dance", "Classical and folk dances including Kathak and Bharatanatyam.", "OSA"},
            {"C2S2 NATSAMRAT CLUB", "Theatre & Acting", "Stage theatre, street plays, voice modulation, and dramatic performances.", "OSA"},
            {"C2S2 PANACHE CLUB", "Modelling & Fashion", "Fashion choreography, styling, runway grooming, and personality development.", "OSA"},
            {"C2S2 REFLECTION CLUB", "Fine Arts & Craft", "Fine arts, live sketching, campus installations, and handicraft design.", "OSA"},
            {"ALGOSORT CLUB", "DSA & Coding", "Problem-solving, competitive coding, algorithms, and technical mastery.", "OSA"},
            {"AKSHAR CLUB", "Writing & Literature", "Creative writing, poetry, spoken word, and literary journalism.", "OSA"},
            {"CAMRAY CLUB", "Film Appreciation", "Cinematography, short filmmaking, editing, and screen appreciation.", "OSA"},
            {"Code2Chill", "Technical & Development", "Software development, hackathons, open source, and innovative projects.", "OSL"},
            {"Nexera A.I", "Artificial Intelligence", "Machine learning, AI agents, practical coding, and intelligent systems.", "OSL"},
            {"Chitkara MUN Society", "Leadership & Diplomacy", "Model United Nations diplomacy, debating, and international relations.", "OSL"},
            {"Chitkara Research Club", "Research & Innovation", "Student research initiatives, paper publications, and innovation challenges.", "OSL"},
            {"DGIT SQUAD", "Esports & Gaming", "Collegiate esports tournaments, competitive gaming, and streaming.", "OSL"},
            {"Athletica Club", "Sports & Athletics", "Campus athletic competitions, physical fitness, and team sports.", "OSL"},
            {"Colour Canvas", "Arts & Design", "Creative painting, digital arts, visual storytelling, and exhibitions.", "OSL"},
            {"Mind Clash", "Quiz & Intellectual", "Trivia, collegiate quiz bowls, general knowledge, and strategic problem-solving.", "OSL"},
            {"The Chitkara Press", "Media & Journalism", "Student-run campus reporting, editorial newsletters, and media coverage.", "OSL"},
            {"Community Happiness Club", "Social Impact", "Community outreach, charity drives, social service, and youth volunteering.", "OSL"}
        };

        for (String[] cd : clubsData) {
            DBUtil.update(
                "INSERT INTO clubs (name, category, description, source) VALUES (?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE category=VALUES(category), description=VALUES(description), source=VALUES(source)",
                cd[0], cd[1], cd[2], cd[3]);
        }
    }

    private static void provisionAllClubHeads(int chiefCoordId, int dhwaniLeadId, int chillLeadId) throws SQLException {
        // Pre-bind flagship demo coordinators
        assignHeadIfMissing("C2S2 DHWANI CLUB", dhwaniLeadId, "Aarav Mehta",
            "Club President & Vocal Lead | B.E. CSE (3rd Year) | Contact: dhwani.lead@chitkara.edu.in | Rhapsody Music Hall");
        assignHeadIfMissing("C2S2 THE BHANGRA REGIMENT CLUB", dhwaniLeadId, "Simranjeet Gill",
            "Folk Dance Captain & Choreographer | B.Tech (4th Year) | Contact: dhwani.lead@chitkara.edu.in | Sportorium Floor");
        assignHeadIfMissing("Code2Chill", chillLeadId, "Riya Kapoor",
            "Technical Head & Hackathon Lead | B.E. CSE (4th Year) | Contact: chill.lead@chitkara.edu.in | Turing Block B");
        assignHeadIfMissing("Nexera A.I", chiefCoordId, "Kabir Malhotra",
            "AI Society Head & Campus Coordinator | B.E. CSE-AI (4th Year) | Contact: coordinator@chitkara.edu.in | Newton Block");

        List<Map<String, Object>> clubs = DBUtil.query(
            "SELECT c.id, c.name, c.category, c.source, c.coordinator_id AS coordinatorId, " +
            "c.head_name AS headName, c.head_info AS headInfo, u.name AS userName, u.email AS userEmail " +
            "FROM clubs c LEFT JOIN users u ON u.id = c.coordinator_id ORDER BY c.id ASC");

        String sharedHeadHash = PasswordUtil.hash("Coord@123");

        for (Map<String, Object> club : clubs) {
            int clubId = ((Number) club.get("id")).intValue();
            String clubName = String.valueOf(club.get("name"));
            String category = club.get("category") != null ? String.valueOf(club.get("category")) : "Student Activities";
            String source = club.get("source") != null ? String.valueOf(club.get("source")) : "OSA";
            Integer coordId = club.get("coordinatorId") != null ? ((Number) club.get("coordinatorId")).intValue() : null;
            String headName = club.get("headName") != null ? String.valueOf(club.get("headName")).trim() : "";
            String headInfo = club.get("headInfo") != null ? String.valueOf(club.get("headInfo")).trim() : "";
            String headEmail = club.get("userEmail") != null ? String.valueOf(club.get("userEmail")).trim() : "";

            if (coordId == null) {
                String derivedName = generateHeadName(clubId);
                String slug = clubName.toLowerCase().replaceAll("[^a-z0-9]+", "");
                if (slug.length() > 14) slug = slug.substring(0, 14);
                if (slug.isEmpty()) slug = "club";
                headEmail = "head." + slug + clubId + "@chitkara.edu.in";
                String rollNo = "2290" + String.format("%06d", clubId);

                coordId = ensureAccountWithHash(derivedName, headEmail, rollNo, sharedHeadHash, "COORDINATOR");
                if (headName.isEmpty()) headName = derivedName;
            } else if (headName.isEmpty()) {
                headName = club.get("userName") != null ? String.valueOf(club.get("userName")) : generateHeadName(clubId);
            }

            if (headInfo.isEmpty()) {
                String program = PROGRAMS[clubId % PROGRAMS.length];
                headInfo = "Club Head (" + source + " - " + category + ") | " + program +
                    " | Contact: " + (headEmail.isEmpty() ? "coordinator@chitkara.edu.in" : headEmail) +
                    " | Approves member requests & leads club events";
            }

            DBUtil.update(
                "UPDATE clubs SET coordinator_id=?, head_name=?, head_info=? WHERE id=?",
                coordId, headName, headInfo, clubId);
        }
    }

    private static void assignHeadIfMissing(String clubName, int coordId, String headName, String headInfo)
            throws SQLException {
        if (coordId <= 0) return;
        DBUtil.update(
            "UPDATE clubs SET coordinator_id=COALESCE(coordinator_id, ?), " +
            "head_name=COALESCE(NULLIF(head_name, ''), ?), " +
            "head_info=COALESCE(NULLIF(head_info, ''), ?) WHERE name=?",
            coordId, headName, headInfo, clubName);
    }

    private static String generateHeadName(int clubId) {
        String first = HEAD_FIRST_NAMES[(clubId * 7) % HEAD_FIRST_NAMES.length];
        String last = HEAD_LAST_NAMES[(clubId * 11 + 3) % HEAD_LAST_NAMES.length];
        return first + " " + last;
    }

    private static void ensureBaselineMembersAndContent(int adminId, int rohitId) throws SQLException {
        List<Map<String, Object>> clubList = DBUtil.query("SELECT id, name, source FROM clubs ORDER BY source, name");
        String defaultHash = PasswordUtil.hash("Student@123");

        for (Map<String, Object> c : clubList) {
            int clubId = ((Number) c.get("id")).intValue();
            List<Map<String, Object>> countRes = DBUtil.query(
                "SELECT COUNT(*) AS cnt FROM club_members WHERE club_id=? AND status='APPROVED'", clubId);
            long currentCount = ((Number) countRes.get(0).get("cnt")).longValue();

            if (currentCount < 6) {
                int needed = (int) (6 - currentCount);
                for (int i = 1; i <= needed; i++) {
                    String rollNo = "241099" + String.format("%02d", clubId) + String.format("%02d", i);
                    String email = "student" + clubId + "_" + i + "@chitkara.edu.in";
                    String name = "Student Member " + clubId + "-" + i;

                    DBUtil.update(
                        "INSERT INTO users (name, email, roll_no, password_hash, role) VALUES (?, ?, ?, ?, 'STUDENT') " +
                        "ON DUPLICATE KEY UPDATE name=VALUES(name)",
                        name, email, rollNo, defaultHash);

                    List<Map<String, Object>> u = DBUtil.query("SELECT id FROM users WHERE email=?", email);
                    if (!u.isEmpty()) {
                        int uid = ((Number) u.get(0).get("id")).intValue();
                        DBUtil.update(
                            "INSERT INTO club_members (user_id, club_id, status) VALUES (?, ?, 'APPROVED') " +
                            "ON DUPLICATE KEY UPDATE status='APPROVED'",
                            uid, clubId);
                    }
                }
            }
        }

        // Seed sample pending requests if none exist so Club Heads can test approval immediately
        List<Map<String, Object>> pendingCount = DBUtil.query(
            "SELECT COUNT(*) AS cnt FROM club_members WHERE status='PENDING'");
        if (!pendingCount.isEmpty() && ((Number) pendingCount.get(0).get("cnt")).longValue() == 0 && rohitId > 0) {
            List<Map<String, Object>> sampleClubs = DBUtil.query(
                "SELECT id FROM clubs WHERE name IN ('C2S2 DHWANI CLUB', 'Nexera A.I')");
            for (Map<String, Object> sc : sampleClubs) {
                int cid = ((Number) sc.get("id")).intValue();
                DBUtil.update(
                    "INSERT IGNORE INTO club_members (user_id, club_id, status) VALUES (?, ?, 'PENDING')",
                    rohitId, cid);
            }
        }

        List<Map<String, Object>> existingEvents = DBUtil.query("SELECT id FROM events LIMIT 1");
        if (existingEvents.isEmpty() && !clubList.isEmpty()) {
            int firstClubId = ((Number) clubList.get(0).get("id")).intValue();
            DBUtil.update(
                "INSERT INTO events (club_id, title, category, event_date, event_time, venue, capacity, description, status) " +
                "VALUES (?, 'Campus Tech & Cultural Fest 2026', 'FEST', '2026-12-20', '10:00 AM', 'Explorium Auditorium', 250, " +
                "'Annual flagship event featuring workshops, performances and competitions.', 'OPEN')",
                firstClubId);
        }

        List<Map<String, Object>> existingAnn = DBUtil.query("SELECT id FROM announcements LIMIT 1");
        if (existingAnn.isEmpty() && adminId > 0) {
            DBUtil.update(
                "INSERT INTO announcements (club_id, author_id, title, message) VALUES (NULL, ?, ?, ?)",
                adminId,
                "Welcome to NEXUS CAMPUS 2026",
                "All OSA & OSL club heads have been assigned. Students can join clubs, book seats, join waitlists, and rate events.");
        }
    }

    private static int ensureAccount(String name, String email, String rollNo, String rawPass, String role) {
        return ensureAccountWithHash(name, email, rollNo, PasswordUtil.hash(rawPass), role);
    }

    private static int ensureAccountWithHash(String name, String email, String rollNo, String preHashed, String role) {
        try {
            Map<String, Object> existing = UserDAO.findByEmail(email);
            if (existing != null) {
                int uid = ((Number) existing.get("id")).intValue();
                String storedHash = existing.get("passwordHash") != null
                    ? String.valueOf(existing.get("passwordHash")) : "";
                if (!PasswordUtil.isValidFormat(storedHash)) {
                    UserDAO.updatePassword(uid, preHashed);
                }
                if (!role.equalsIgnoreCase(String.valueOf(existing.get("role")))) {
                    UserDAO.setRole(uid, role);
                }
                return uid;
            }
            String finalRoll = rollNo;
            int suffix = 0;
            while (UserDAO.existsByRollNo(finalRoll) && suffix < 99) {
                suffix++;
                finalRoll = "99" + String.format("%08d", Math.abs((email + suffix).hashCode()) % 100_000_000);
            }
            return (int) UserDAO.createWithRole(name, email, finalRoll, preHashed, role);
        } catch (SQLException e) {
            System.err.println("[WARNING] Could not provision account " + email + ": " + e.getMessage());
            return -1;
        }
    }
}
