package com.nexus.cli;

import com.nexus.dao.*;
import com.nexus.exception.AuthorizationException;
import com.nexus.exception.ValidationException;
import com.nexus.model.ClubSummary;
import com.nexus.model.EventSummary;
import com.nexus.model.Role;
import com.nexus.model.SessionContext;
import com.nexus.security.SecurityService;
import com.nexus.service.StreamReportService;
import com.nexus.service.StreamReportService.CategoryMetrics;
import com.nexus.util.AuditLogger;
import com.nexus.util.PasswordUtil;
import com.nexus.util.ValidationUtil;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;

/**
 * AdminCLI — Executive Admin Portal (Strictly ADMIN-only).
 * Handles all site-wide administration: KPIs, Users & Roles, Lockout Unlock,
 * Club CRUD, Club Head Assignment & Info, Membership Oversight, Campus Events,
 * Announcements, Feedback Insights, Stream Analytics & Audit Logs.
 */
public class AdminCLI {

    public static void showMenu(SessionContext session) {
        try {
            SecurityService.requireRole(session, Role.ADMIN);
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
            return;
        }

        while (true) {
            ConsoleUtil.section("Executive Admin Portal — NEXUS CAMPUS (" + session.getName() + ")");
            System.out.println("  1. System Health & Dashboard KPI Metrics");
            System.out.println("  2. User Directory, Search, Role Control & Account Unlock");
            System.out.println("  3. Club Administration (List, Details, Create, Update, Delete)");
            System.out.println("  4. Assign Club Head & Update Head Info");
            System.out.println("  5. Pending Club Membership Requests Oversight (All Clubs)");
            System.out.println("  6. Campus Events Oversight & Lifecycle");
            System.out.println("  7. Campus Announcements & Notice Board Management");
            System.out.println("  8. Analytical Report: Top Clubs by Membership");
            System.out.println("  9. Analytical Report: Top Events by Bookings & Feedback Ratings");
            System.out.println(" 10. Analytical Report: Campus Attendance Roster & Rate %");
            System.out.println(" 11. Analytical Report: Club Membership Status Breakdown");
            System.out.println(" 12. Export Full System Analytics (Concurrent ExecutorService)");
            System.out.println(" 13. Stream Analytics: Category Grouping & High-Demand Events");
            System.out.println(" 14. View Security & Activity Audit Log (Re-Auth Protected)");
            System.out.println(" 15. Change My Password");
            System.out.println("  0. Return to Main Menu");

            int choice = ConsoleUtil.readInt("Select option", 0, 15);
            switch (choice) {
                case 1 -> showDashboardStats();
                case 2 -> manageUsers(session);
                case 3 -> manageClubs(session);
                case 4 -> assignClubHead(session);
                case 5 -> managePendingMemberships(session);
                case 6 -> manageEvents(session);
                case 7 -> manageAnnouncements(session);
                case 8 -> reportTopClubs();
                case 9 -> reportTopEventsAndRatings();
                case 10 -> reportAttendance();
                case 11 -> reportMembershipBreakdown();
                case 12 -> exportReportConcurrently(session);
                case 13 -> showStreamInsights();
                case 14 -> viewSecurityAuditLog(session);
                case 15 -> AuthCLI.changePassword(session);
                case 0 -> { return; }
            }
            ConsoleUtil.pause();
        }
    }

    private static boolean requireAdminReauth(SessionContext session, String actionLabel) throws SQLException {
        ConsoleUtil.warn("Security Verification Required before: " + actionLabel);
        String pass = ConsoleUtil.readPassword("Re-enter Admin Password");
        if (!SecurityService.verifyCurrentUserPassword(session, pass)) {
            ConsoleUtil.error("Re-authentication failed. Action aborted.");
            return false;
        }
        return true;
    }

    private static void showDashboardStats() {
        ConsoleUtil.section("NEXUS CAMPUS Executive Health Dashboard");
        try {
            Map<String, Object> stats = ReportDAO.dashboardStats();
            System.out.println(ConsoleUtil.BOLD + "================= CORE SYSTEM METRICS =================" + ConsoleUtil.RESET);
            System.out.println(" Total Registered Users   : " + stats.getOrDefault("totalUsers", 0));
            System.out.println("   |- Students            : " + stats.getOrDefault("totalStudents", 0));
            System.out.println("   |- Club Heads / Coord. : " + stats.getOrDefault("totalCoordinators", 0));
            System.out.println("   '- Administrators      : " + stats.getOrDefault("totalAdmins", 0));
            System.out.println(" Total Chitkara Clubs     : " + stats.getOrDefault("totalClubs", 0));
            System.out.println("   |- OSA Societies       : " + stats.getOrDefault("osaClubs", 0));
            System.out.println("   '- OSL Chapters        : " + stats.getOrDefault("oslClubs", 0));
            System.out.println(" Total Campus Events      : " + stats.getOrDefault("totalEvents", 0));
            System.out.println("   |- Open for Booking    : " + stats.getOrDefault("openEvents", 0));
            System.out.println("   '- Concluded / Done    : " + stats.getOrDefault("doneEvents", 0));
            System.out.println(" Total Event Seat Passes  : " + stats.getOrDefault("totalBookings", 0));
            System.out.println(" Gate Attendance Checked  : " + stats.getOrDefault("totalMarked", 0));
            System.out.println("   |- Present at Venue    : " + stats.getOrDefault("totalPresent", 0));
            System.out.println("   '- Absent              : " + stats.getOrDefault("totalAbsent", 0));
            System.out.println(" Total Club Memberships   : " + stats.getOrDefault("totalMemberships", 0));
            System.out.println("   |- Approved Members    : " + stats.getOrDefault("approvedMemberships", 0));
            System.out.println("   |- Pending Review      : " + stats.getOrDefault("pendingMemberships", 0));
            System.out.println("   '- Rejected Requests   : " + stats.getOrDefault("rejectedMemberships", 0));
            System.out.println(ConsoleUtil.BOLD + "=======================================================" + ConsoleUtil.RESET);
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load dashboard metrics: " + e.getMessage());
        }
    }

    private static void manageUsers(SessionContext session) {
        ConsoleUtil.section("User Directory & Access Control");
        try {
            System.out.println("Filter View: 1. Search by Keyword | 2. View Admins & Coordinators | 3. View All Users | 0. Back");
            int viewOpt = ConsoleUtil.readInt("View choice", 0, 3);
            if (viewOpt == 0) return;

            List<Map<String, Object>> users;
            if (viewOpt == 1) {
                String kw = ConsoleUtil.readString("Search keyword (name / email / roll no)");
                String roleFilter = ConsoleUtil.readString("Role filter (ALL / STUDENT / COORDINATOR / ADMIN, Enter=ALL)");
                users = UserDAO.search(kw, roleFilter);
            } else if (viewOpt == 2) {
                users = new ArrayList<>(UserDAO.search(null, "ADMIN"));
                users.addAll(UserDAO.search(null, "COORDINATOR"));
            } else {
                users = UserDAO.listAll();
            }

            List<String> headers = List.of("ID", "Name", "Email", "Roll No", "Role", "Created At");
            List<List<String>> rows = new ArrayList<>();
            int limit = Math.min(users.size(), 100);
            for (int i = 0; i < limit; i++) {
                Map<String, Object> u = users.get(i);
                rows.add(List.of(
                    String.valueOf(u.get("id")),
                    String.valueOf(u.get("name")),
                    String.valueOf(u.get("email")),
                    String.valueOf(u.get("rollNo")),
                    "[" + u.get("role") + "]",
                    String.valueOf(u.get("createdAt"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);
            if (users.size() > 100) {
                ConsoleUtil.info("Showing first 100 of " + users.size() + " matching users. Use keyword search to narrow down.");
            }

            System.out.println("Actions: 1. Change User Role | 2. Reset User Password | 3. Unlock Locked Account | 0. Back");
            int opt = ConsoleUtil.readInt("Choice", 0, 3);
            if (opt == 1) {
                int uid = ConsoleUtil.readInt("Enter User ID", 1, 99999);
                Map<String, Object> target = UserDAO.findById(uid);
                if (target == null) {
                    ConsoleUtil.error("User not found.");
                    return;
                }
                System.out.println("Modifying role for: " + target.get("name") + " (Current: " + target.get("role") + ")");
                System.out.println("Select New Role: 1. STUDENT | 2. COORDINATOR | 3. ADMIN | 0. Cancel");
                int rc = ConsoleUtil.readInt("Role choice", 0, 3);
                String newRole = switch (rc) {
                    case 1 -> "STUDENT";
                    case 2 -> "COORDINATOR";
                    case 3 -> "ADMIN";
                    default -> null;
                };
                if (newRole != null) {
                    SecurityService.preventSelfDemotion(session, uid, newRole);
                    if ("ADMIN".equals(newRole) && !requireAdminReauth(session, "Grant ADMIN Role")) {
                        return;
                    }
                    UserDAO.setRole(uid, newRole);
                    AuditLogger.log("WARN", session.getEmail(), "ROLE_CHANGED",
                        "TargetUserID=" + uid + ", NewRole=" + newRole);
                    ConsoleUtil.success("User #" + uid + " updated to role: [" + newRole + "]");
                }
            } else if (opt == 2) {
                int uid = ConsoleUtil.readInt("Enter User ID", 1, 99999);
                Map<String, Object> target = UserDAO.findById(uid);
                if (target == null) {
                    ConsoleUtil.error("User not found.");
                    return;
                }
                if (!requireAdminReauth(session, "Reset Password for " + target.get("email"))) {
                    return;
                }
                String newPass = ConsoleUtil.readValidated(
                    "Enter New Strong Password (8+ chars, Aa1@)",
                    ValidationUtil::validatePasswordStrength);
                if (UserDAO.updatePassword(uid, PasswordUtil.hash(newPass))) {
                    SecurityService.unlockAccount(String.valueOf(target.get("email")));
                    AuditLogger.log("WARN", session.getEmail(), "ADMIN_RESET_PASSWORD",
                        "TargetUserID=" + uid + ", Email=" + target.get("email"));
                    ConsoleUtil.success("Password reset for " + target.get("email") + ".");
                } else {
                    ConsoleUtil.error("Failed to reset password.");
                }
            } else if (opt == 3) {
                String email = ConsoleUtil.readRequiredString("Enter Email to unlock");
                if (SecurityService.unlockAccount(email)) {
                    ConsoleUtil.success("Cleared login lockout for " + email.trim().toLowerCase() + ".");
                } else {
                    ConsoleUtil.info("No active lockout record found for " + email.trim().toLowerCase() + ".");
                }
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Error managing users: " + e.getMessage());
        }
    }

    private static void manageClubs(SessionContext session) {
        ConsoleUtil.section("Chitkara University Clubs Administration");
        System.out.println("1. List All Clubs | 2. View Club & Head Details | 3. Add New Club | 4. Edit Club | 5. Delete Club | 0. Back");
        int act = ConsoleUtil.readInt("Choice", 0, 5);

        try {
            switch (act) {
                case 1 -> ConsoleUtil.printClubsTable(ClubDAO.list(), true);
                case 2 -> {
                    int cid = ConsoleUtil.readInt("Enter Club ID", 1, 99999);
                    Map<String, Object> c = ClubDAO.find(cid);
                    if (c == null) ConsoleUtil.error("Club not found.");
                    else ConsoleUtil.printClubDetails(c);
                }
                case 3 -> {
                    String name = ConsoleUtil.readValidated("Club Name",
                        raw -> ValidationUtil.validateText(raw, "Club Name", 2, 150));
                    String source = ConsoleUtil.readValidated("Governing Body (OSA / OSL / OTHER)",
                        ValidationUtil::validateClubSource);
                    String category = ConsoleUtil.readValidated("Category (e.g. Technical / Dance / Music)",
                        raw -> ValidationUtil.validateText(raw, "Category", 2, 100));
                    String desc = ConsoleUtil.readValidated("Description",
                        raw -> ValidationUtil.validateText(raw, "Description", 5, 1000));
                    String headName = ConsoleUtil.readValidated("Head of Club Name",
                        raw -> ValidationUtil.validateText(raw, "Head Name", 2, 120));
                    String headInfo = ConsoleUtil.readValidated("Head Info (Designation / Dept / Contact)",
                        raw -> ValidationUtil.validateText(raw, "Head Info", 5, 500));

                    long id = ClubDAO.create(name, category, desc, source, "", null, headName, headInfo);
                    AuditLogger.log("INFO", session.getEmail(), "CLUB_CREATED", "ClubID=" + id + ", Name=" + name);
                    ConsoleUtil.success("New club registered! ID: #" + id + " (Use Option 4 to link a Coordinator User ID if needed)");
                }
                case 4 -> {
                    int cid = ConsoleUtil.readInt("Enter Club ID to edit", 1, 99999);
                    Map<String, Object> c = ClubDAO.find(cid);
                    if (c == null) {
                        ConsoleUtil.error("Club not found.");
                        return;
                    }
                    String name = ConsoleUtil.readOptionalString("Club Name", String.valueOf(c.get("name")));
                    String sourceRaw = ConsoleUtil.readOptionalString("Source (OSA/OSL/OTHER)", String.valueOf(c.get("source")));
                    String source;
                    try {
                        source = ValidationUtil.validateClubSource(sourceRaw);
                    } catch (ValidationException ve) {
                        ConsoleUtil.error(ve.getMessage());
                        return;
                    }
                    String cat = ConsoleUtil.readOptionalString("Category", String.valueOf(c.get("category")));
                    String desc = ConsoleUtil.readOptionalString("Description", String.valueOf(c.get("description")));
                    String headName = ConsoleUtil.readOptionalString("Head of Club Name",
                        c.get("headName") != null ? String.valueOf(c.get("headName")) : "");
                    String headInfo = ConsoleUtil.readOptionalString("Head Info",
                        c.get("headInfo") != null ? String.valueOf(c.get("headInfo")) : "");
                    Integer coordId = c.get("coordinatorId") != null ? ((Number) c.get("coordinatorId")).intValue() : null;
                    ClubDAO.update(cid, name, cat, desc, source, "", coordId, headName, headInfo);
                    AuditLogger.log("INFO", session.getEmail(), "CLUB_UPDATED", "ClubID=" + cid);
                    ConsoleUtil.success("Club #" + cid + " updated successfully.");
                }
                case 5 -> {
                    int cid = ConsoleUtil.readInt("Enter Club ID to delete", 1, 99999);
                    Map<String, Object> c = ClubDAO.find(cid);
                    if (c == null) {
                        ConsoleUtil.error("Club not found.");
                        return;
                    }
                    if (!ConsoleUtil.confirm("Delete '" + c.get("name") + "'? This cascades to memberships!")) return;
                    if (!requireAdminReauth(session, "Delete Club #" + cid)) return;
                    ClubDAO.delete(cid);
                    AuditLogger.log("WARN", session.getEmail(), "CLUB_DELETED", "ClubID=" + cid);
                    ConsoleUtil.success("Club #" + cid + " deleted.");
                }
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Database error in club management: " + e.getMessage());
        }
    }

    private static void assignClubHead(SessionContext session) {
        ConsoleUtil.section("Assign Club Head & Update Head Info");
        int clubId = ConsoleUtil.readInt("Enter Club ID", 1, 99999);
        int userId = ConsoleUtil.readInt("Enter Head / Coordinator User ID (or 0 to unassign login)", 0, 99999);

        try {
            Map<String, Object> club = ClubDAO.find(clubId);
            if (club == null) {
                ConsoleUtil.error("Club not found.");
                return;
            }

            if (userId == 0) {
                ClubDAO.assignCoordinator(clubId, null);
                AuditLogger.log("INFO", session.getEmail(), "CLUB_HEAD_UNASSIGNED", "ClubID=" + clubId);
                ConsoleUtil.success("Head login unassigned from " + club.get("name"));
                return;
            }

            Map<String, Object> user = UserDAO.findById(userId);
            if (user == null) {
                ConsoleUtil.error("User not found.");
                return;
            }

            if ("STUDENT".equals(user.get("role"))) {
                UserDAO.setRole(userId, "COORDINATOR");
                ConsoleUtil.info("User role upgraded to COORDINATOR so they can approve club members.");
            }

            String defaultHeadName = String.valueOf(user.get("name"));
            String headName = ConsoleUtil.readOptionalString("Head Display Name", defaultHeadName);
            String currentInfo = club.get("headInfo") != null ? String.valueOf(club.get("headInfo")) : "";
            String headInfo = ConsoleUtil.readOptionalString("Head Info (Dept / Bio / Contact)",
                currentInfo.isEmpty() ? ("Club Head | Contact: " + user.get("email")) : currentInfo);

            ClubDAO.assignHead(clubId, userId, headName, headInfo);
            NotificationDAO.push(userId, "You have been assigned as Head of Club for '" + club.get("name") + "'.");
            AuditLogger.log("INFO", session.getEmail(), "CLUB_HEAD_ASSIGNED", "ClubID=" + clubId + ", UserID=" + userId);
            ConsoleUtil.success(headName + " assigned as Head of " + club.get("name") + "!");
        } catch (SQLException e) {
            ConsoleUtil.error("Database error: " + e.getMessage());
        }
    }

    private static void managePendingMemberships(SessionContext session) {
        ConsoleUtil.section("All Pending Club Membership Requests (Admin Oversight)");
        try {
            List<Map<String, Object>> pending = MembershipDAO.pending(true, session.getUserId());
            if (pending.isEmpty()) {
                ConsoleUtil.info("No pending club membership requests across campus.");
                return;
            }

            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> m : pending) {
                rows.add(List.of(
                    String.valueOf(m.get("id")),
                    String.valueOf(m.get("clubName")),
                    String.valueOf(m.get("userName")),
                    String.valueOf(m.get("userEmail")),
                    String.valueOf(m.get("rollNo")),
                    String.valueOf(m.get("requestedAt"))
                ));
            }
            ConsoleUtil.printTable(List.of("Req ID", "Club", "Student", "Email", "Roll No", "Requested At"), rows);

            int reqId = ConsoleUtil.readInt("Enter Request ID to decide (0 to skip)", 0, 99999);
            if (reqId == 0) return;

            Map<String, Object> req = MembershipDAO.find(reqId);
            if (req == null) {
                ConsoleUtil.error("Request not found.");
                return;
            }
            int studentId = ((Number) req.get("userId")).intValue();
            System.out.println("1. APPROVE | 2. REJECT | 0. CANCEL");
            int dec = ConsoleUtil.readInt("Choice", 0, 2);
            if (dec == 1) {
                MembershipDAO.setStatus(reqId, "APPROVED");
                NotificationDAO.push(studentId,
                    "Your membership request for '" + req.get("clubName") + "' was APPROVED by Campus Admin.");
                AuditLogger.log("INFO", session.getEmail(), "ADMIN_MEMBERSHIP_APPROVED", "ReqID=" + reqId);
                ConsoleUtil.success("Membership approved & student notified.");
            } else if (dec == 2) {
                MembershipDAO.setStatus(reqId, "REJECTED");
                NotificationDAO.push(studentId,
                    "Your membership request for '" + req.get("clubName") + "' was REJECTED by Campus Admin.");
                AuditLogger.log("INFO", session.getEmail(), "ADMIN_MEMBERSHIP_REJECTED", "ReqID=" + reqId);
                ConsoleUtil.warn("Membership rejected & student notified.");
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Database error: " + e.getMessage());
        }
    }

    private static void manageEvents(SessionContext session) {
        ConsoleUtil.section("Campus Events Oversight");
        try {
            ConsoleUtil.printEventsTable(EventDAO.list(null, "ALL"), false);

            System.out.println("1. Change Event Status | 2. Delete Event | 0. Back");
            int act = ConsoleUtil.readInt("Choice", 0, 2);
            if (act == 1) {
                int eid = ConsoleUtil.readInt("Enter Event ID", 1, 99999);
                if (EventDAO.find(eid) == null) {
                    ConsoleUtil.error("Event #" + eid + " not found.");
                    return;
                }
                System.out.println("Status: 1. OPEN | 2. DONE | 3. CANCELLED");
                int st = ConsoleUtil.readInt("Select", 1, 3);
                String s = switch (st) {
                    case 1 -> "OPEN";
                    case 2 -> "DONE";
                    default -> "CANCELLED";
                };
                EventDAO.setStatus(eid, s);
                AuditLogger.log("INFO", session.getEmail(), "EVENT_STATUS_ADMIN", "EventID=" + eid + ", Status=" + s);
                ConsoleUtil.success("Event status updated to [" + s + "]");
            } else if (act == 2) {
                int eid = ConsoleUtil.readInt("Enter Event ID to delete", 1, 99999);
                if (EventDAO.find(eid) == null) {
                    ConsoleUtil.error("Event #" + eid + " not found.");
                    return;
                }
                if (!ConsoleUtil.confirm("Delete event? This cascades to bookings!")) return;
                if (!requireAdminReauth(session, "Delete Event #" + eid)) return;
                EventDAO.delete(eid);
                AuditLogger.log("WARN", session.getEmail(), "EVENT_DELETED", "EventID=" + eid);
                ConsoleUtil.success("Event #" + eid + " deleted.");
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Error managing events: " + e.getMessage());
        }
    }

    private static void manageAnnouncements(SessionContext session) {
        ConsoleUtil.section("Campus Announcements & Notice Board Management");
        try {
            ConsoleUtil.printAnnouncements(AnnouncementDAO.listRecent(15));
            System.out.println("1. Post Campus-Wide Announcement | 2. Delete Announcement by ID | 0. Back");
            int act = ConsoleUtil.readInt("Choice", 0, 2);
            if (act == 1) {
                String title = ConsoleUtil.readValidated("Announcement Title",
                    raw -> ValidationUtil.validateText(raw, "Title", 3, 150));
                String msg = ConsoleUtil.readValidated("Announcement Message",
                    raw -> ValidationUtil.validateText(raw, "Message", 5, 1000));
                long id = AnnouncementDAO.create(null, session.getUserId(), title, msg);
                AuditLogger.log("INFO", session.getEmail(), "CAMPUS_ANNOUNCEMENT_POSTED", "AnnID=" + id);
                ConsoleUtil.success("Campus-wide announcement #" + id + " posted!");
            } else if (act == 2) {
                int aid = ConsoleUtil.readInt("Enter Announcement ID", 1, 99999);
                if (AnnouncementDAO.delete(aid)) {
                    AuditLogger.log("WARN", session.getEmail(), "ANNOUNCEMENT_DELETED", "AnnID=" + aid);
                    ConsoleUtil.success("Announcement #" + aid + " deleted.");
                } else {
                    ConsoleUtil.error("Announcement #" + aid + " not found.");
                }
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Error managing announcements: " + e.getMessage());
        }
    }

    private static void reportTopClubs() {
        ConsoleUtil.section("Report: Top Student Clubs by Approved Membership");
        try {
            List<Map<String, Object>> list = ReportDAO.topClubsByMembers(15);
            List<String> headers = List.of("Rank", "Club Name", "Category", "Governing Body", "Approved Members");
            List<List<String>> rows = new ArrayList<>();
            int rank = 1;
            for (Map<String, Object> c : list) {
                rows.add(List.of(
                    "#" + rank++,
                    String.valueOf(c.get("name")),
                    String.valueOf(c.get("category")),
                    String.valueOf(c.get("source")),
                    String.valueOf(c.get("memberCount"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);
        } catch (SQLException e) {
            ConsoleUtil.error("Error loading top clubs report: " + e.getMessage());
        }
    }

    private static void reportTopEventsAndRatings() {
        ConsoleUtil.section("Report: Top Campus Events & Student Feedback Ratings");
        try {
            List<Map<String, Object>> list = ReportDAO.topEventsByBookings(15);
            List<String> headers = List.of("Rank", "Event Title", "Club", "Date", "Venue", "Booked Passes");
            List<List<String>> rows = new ArrayList<>();
            int rank = 1;
            for (Map<String, Object> ev : list) {
                rows.add(List.of(
                    "#" + rank++,
                    String.valueOf(ev.get("title")),
                    String.valueOf(ev.get("clubName") != null ? ev.get("clubName") : "Campus-Wide"),
                    String.valueOf(ev.get("eventDate")),
                    String.valueOf(ev.get("venue")),
                    String.valueOf(ev.get("bookingCount"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);

            List<Map<String, Object>> rated = FeedbackDAO.topRatedEvents(10);
            if (!rated.isEmpty()) {
                System.out.println(ConsoleUtil.BOLD + "\nTop-Rated Events by Student Reviews:" + ConsoleUtil.RESET);
                List<List<String>> rRows = new ArrayList<>();
                for (Map<String, Object> r : rated) {
                    rRows.add(List.of(
                        String.valueOf(r.get("eventId")),
                        String.valueOf(r.get("eventTitle")),
                        String.valueOf(r.get("clubName")),
                        r.get("avgRating") + " / 5.0",
                        String.valueOf(r.get("reviewCount"))
                    ));
                }
                ConsoleUtil.printTable(List.of("Event ID", "Event Title", "Club", "Avg Rating", "Reviews"), rRows);
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Error loading top events report: " + e.getMessage());
        }
    }

    private static void reportAttendance() {
        ConsoleUtil.section("Report: Event Attendance Verification & % Turnout");
        try {
            ConsoleUtil.printAttendanceSummaryTable(ReportDAO.attendanceSummary(null));
        } catch (SQLException e) {
            ConsoleUtil.error("Error loading attendance report: " + e.getMessage());
        }
    }

    private static void reportMembershipBreakdown() {
        ConsoleUtil.section("Report: Club Membership Application Status Breakdown");
        try {
            List<Map<String, Object>> list = ReportDAO.clubMembershipBreakdown();
            List<String> headers = List.of("Club Name", "Office", "Pending", "Approved", "Rejected", "Total Requests");
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> m : list) {
                rows.add(List.of(
                    String.valueOf(m.get("name")),
                    String.valueOf(m.get("source")),
                    String.valueOf(m.get("pending")),
                    String.valueOf(m.get("approved")),
                    String.valueOf(m.get("rejected")),
                    String.valueOf(m.get("totalRequests"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);
        } catch (SQLException e) {
            ConsoleUtil.error("Error loading membership breakdown: " + e.getMessage());
        }
    }

    private static void exportReportConcurrently(SessionContext session) {
        ConsoleUtil.section("Concurrent Executive Report Export (ExecutorService)");
        try {
            Path outFile = StreamReportService.exportExecutiveReportConcurrently(session.getEmail());
            ConsoleUtil.success("Report generated concurrently and saved to: " + outFile.toString());
        } catch (Exception e) {
            ConsoleUtil.error("Failed to export report: " + e.getMessage());
        }
    }

    private static void showStreamInsights() {
        ConsoleUtil.section("Stream API Analytics — Category Grouping & Occupancy");
        try {
            List<ClubSummary> clubs = StreamReportService.toClubSummaries(ClubDAO.list());
            List<CategoryMetrics> categories = StreamReportService.aggregateClubsByCategory(clubs);

            System.out.println(ConsoleUtil.BOLD + "1) Club Distribution by Category (Collectors.groupingBy):" + ConsoleUtil.RESET);
            List<List<String>> catRows = new ArrayList<>();
            for (CategoryMetrics m : categories) {
                catRows.add(List.of(
                    m.category,
                    String.valueOf(m.clubCount),
                    String.valueOf(m.totalMembers),
                    String.valueOf(m.totalEvents)
                ));
            }
            ConsoleUtil.printTable(List.of("Category", "Clubs", "Total Members", "Total Events"), catRows);

            List<EventSummary> events = StreamReportService.toEventSummaries(EventDAO.list(null, "ALL"));
            List<EventSummary> hotEvents = StreamReportService.findHighDemandEvents(events, 75.0);
            double avgOccupancy = StreamReportService.averageCappedOccupancy(events);

            System.out.println(ConsoleUtil.BOLD + "\n2) High-Demand Capped Events (>= 75% Seat Occupancy):" + ConsoleUtil.RESET);
            List<List<String>> evRows = new ArrayList<>();
            for (EventSummary ev : hotEvents) {
                evRows.add(List.of(
                    String.valueOf(ev.getId()),
                    ev.getTitle(),
                    ev.getBookedCount() + "/" + ev.getCapacity(),
                    String.format("%.1f%%", ev.getOccupancyPercent())
                ));
            }
            ConsoleUtil.printTable(List.of("ID", "Event Title", "Booked/Cap", "Occupancy %"), evRows);
            ConsoleUtil.info(String.format("Campus Average Occupancy (capped events): %.1f%%", avgOccupancy));
        } catch (SQLException e) {
            ConsoleUtil.error("Stream analytics error: " + e.getMessage());
        }
    }

    private static void viewSecurityAuditLog(SessionContext session) {
        ConsoleUtil.section("Security & Activity Audit Log");
        try {
            if (!requireAdminReauth(session, "View Security Audit Log")) return;
            String filter = ConsoleUtil.readString("Filter keyword/level (e.g. WARN, LOGIN, ROLE, or Enter for all)");
            List<String> lines = AuditLogger.readRecent(filter, 30);
            if (lines.isEmpty()) {
                ConsoleUtil.info("(No matching audit entries in " + AuditLogger.getLogPath() + ")");
                return;
            }
            for (String line : lines) {
                System.out.println("  " + line);
            }
            ConsoleUtil.info("Showing latest " + lines.size() + " entries from " + AuditLogger.getLogPath());
        } catch (Exception e) {
            ConsoleUtil.error("Unable to read audit log: " + e.getMessage());
        }
    }
}
