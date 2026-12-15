package com.nexus.cli;

import com.nexus.dao.*;
import com.nexus.exception.AuthorizationException;
import com.nexus.model.Role;
import com.nexus.model.SessionContext;
import com.nexus.security.SecurityService;
import com.nexus.util.AuditLogger;
import com.nexus.util.FilePersistenceUtil;
import com.nexus.util.ValidationUtil;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;

/**
 * CoordinatorCLI — Club Head & Coordinator Portal.
 * Handles Club Head info, Membership Approvals (single & bulk), Roster Management,
 * Club Events, Waitlists, Attendance, Feedback, and Announcements.
 * Enforces strict club & event ownership checks on every action.
 */
public class CoordinatorCLI {

    public static void showMenu(SessionContext session) {
        try {
            SecurityService.requireRole(session, Role.COORDINATOR);
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
            return;
        }

        int coordinatorUserId = session.getUserId();
        while (true) {
            ConsoleUtil.section("Club Head & Coordinator Portal — " + session.getName());
            System.out.println("  1. My Managed Clubs & Head Info");
            System.out.println("  2. Update My Club Head Name / Info");
            System.out.println("  3. Review & Approve Pending Club Membership Requests");
            System.out.println("  4. View / Manage Approved Club Members Roster (Remove / Export CSV)");
            System.out.println("  5. Post & View Club Announcements");
            System.out.println("  6. Create New Club Event / Workshop");
            System.out.println("  7. View & Manage My Club Events (Edit / Status / Cancel)");
            System.out.println("  8. View Event Attendee Bookings & Waitlist");
            System.out.println("  9. Mark Student Attendance (PRESENT / ABSENT)");
            System.out.println(" 10. View Club Attendance Stats & Event Feedback Ratings");
            System.out.println(" 11. Export Event Attendee Roster to CSV");
            System.out.println(" 12. Change My Password");
            System.out.println("  0. Return to Main Menu");

            int choice = ConsoleUtil.readInt("Select option", 0, 12);
            switch (choice) {
                case 1 -> showManagedClubs(coordinatorUserId);
                case 2 -> updateMyClubHeadInfo(session);
                case 3 -> reviewPendingRequests(session);
                case 4 -> manageClubRoster(session);
                case 5 -> manageClubAnnouncements(session);
                case 6 -> createClubEvent(session);
                case 7 -> manageClubEvents(session);
                case 8 -> viewEventAttendeesAndWaitlist(session);
                case 9 -> markAttendance(session);
                case 10 -> viewAttendanceAndFeedbackStats(session);
                case 11 -> exportAttendeesCsv(session);
                case 12 -> AuthCLI.changePassword(session);
                case 0 -> { return; }
            }
            ConsoleUtil.pause();
        }
    }

    private static Integer selectManagedClubId(SessionContext session) throws SQLException, AuthorizationException {
        List<Map<String, Object>> myClubs = ClubDAO.listByCoordinator(session.getUserId());
        if (myClubs.isEmpty()) {
            ConsoleUtil.warn("You are not currently assigned as Club Head / Coordinator for any club.");
            ConsoleUtil.info("An administrator can assign you to a club from the Admin Portal.");
            return null;
        }
        if (myClubs.size() == 1) {
            int cid = ((Number) myClubs.get(0).get("id")).intValue();
            System.out.println("Selected Club: " + myClubs.get(0).get("name"));
            return cid;
        }
        ConsoleUtil.printClubsTable(myClubs, false);
        int clubId = ConsoleUtil.readInt("Enter Club ID", 1, 99999);
        SecurityService.requireClubCoordinator(session, clubId);
        return clubId;
    }

    private static void showManagedClubs(int coordId) {
        ConsoleUtil.section("Clubs Under Your Leadership");
        try {
            List<Map<String, Object>> clubs = ClubDAO.listByCoordinator(coordId);
            if (clubs.isEmpty()) {
                ConsoleUtil.warn("You are not currently assigned as Club Head / Coordinator for any club.");
                ConsoleUtil.info("An administrator can assign you to a club from the Admin Portal.");
                return;
            }
            ConsoleUtil.printClubsTable(clubs, true);
            for (Map<String, Object> c : clubs) {
                System.out.println("  * " + ConsoleUtil.BOLD + c.get("name") + ConsoleUtil.RESET
                    + " | Head: " + c.get("headName") + " | Pending Requests: " + c.getOrDefault("pendingCount", 0));
                System.out.println("    Info: " + c.get("headInfo"));
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Error reading clubs: " + e.getMessage());
        }
    }

    private static void updateMyClubHeadInfo(SessionContext session) {
        ConsoleUtil.section("Update Club Head Name & Info");
        try {
            Integer clubId = selectManagedClubId(session);
            if (clubId == null) return;
            Map<String, Object> club = ClubDAO.find(clubId);
            if (club == null) {
                ConsoleUtil.error("Club not found.");
                return;
            }
            String currentName = club.get("headName") != null ? String.valueOf(club.get("headName")) : session.getName();
            String currentInfo = club.get("headInfo") != null ? String.valueOf(club.get("headInfo")) : "";

            String newName = ConsoleUtil.readOptionalString("Head of Club Name", currentName);
            String newInfo = ConsoleUtil.readOptionalString("Head Info (Designation / Dept / Contact / Bio)", currentInfo);

            String validatedName = ValidationUtil.validateText(newName, "Head Name", 2, 120);
            String validatedInfo = ValidationUtil.validateText(newInfo, "Head Info", 5, 500);

            if (ClubDAO.updateHeadInfo(clubId, validatedName, validatedInfo)) {
                AuditLogger.log("INFO", session.getEmail(), "CLUB_HEAD_INFO_UPDATED", "ClubID=" + clubId);
                ConsoleUtil.success("Club Head profile updated for " + club.get("name") + "!");
            } else {
                ConsoleUtil.error("Could not update Club Head info.");
            }
        } catch (AuthorizationException | com.nexus.exception.ValidationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Database error: " + e.getMessage());
        }
    }

    private static void reviewPendingRequests(SessionContext session) {
        ConsoleUtil.section("Pending Club Membership Requests");
        try {
            List<Map<String, Object>> pending = MembershipDAO.pending(false, session.getUserId());
            if (pending.isEmpty()) {
                ConsoleUtil.info("No pending membership requests for your clubs.");
                return;
            }

            List<String> headers = List.of("Request ID", "Club ID", "Club Name", "Student Name", "Email", "Roll No", "Requested At");
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> m : pending) {
                rows.add(List.of(
                    String.valueOf(m.get("id")),
                    String.valueOf(m.get("clubId")),
                    String.valueOf(m.get("clubName")),
                    String.valueOf(m.get("userName")),
                    String.valueOf(m.get("userEmail")),
                    String.valueOf(m.get("rollNo")),
                    String.valueOf(m.get("requestedAt"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);

            System.out.println("Actions: 1. Decide Single Request ID | 2. Approve ALL Pending for a Club | 0. Back");
            int action = ConsoleUtil.readInt("Choice", 0, 2);
            if (action == 0) return;

            if (action == 2) {
                Integer clubId = selectManagedClubId(session);
                if (clubId == null) return;
                List<Map<String, Object>> clubPending = MembershipDAO.listPendingByClub(clubId);
                if (clubPending.isEmpty()) {
                    ConsoleUtil.info("No pending requests for Club #" + clubId + ".");
                    return;
                }
                if (!ConsoleUtil.confirm("Approve all " + clubPending.size() + " pending request(s)?")) return;
                int updated = MembershipDAO.approveAllPendingForClub(clubId);
                for (Map<String, Object> req : clubPending) {
                    int targetUserId = ((Number) req.get("userId")).intValue();
                    NotificationDAO.push(targetUserId,
                        "Your membership request for '" + req.get("clubName") + "' was APPROVED by the Club Head.");
                }
                AuditLogger.log("INFO", session.getEmail(), "MEMBERSHIP_BULK_APPROVED",
                    "ClubID=" + clubId + ", Count=" + updated);
                ConsoleUtil.success("Bulk approved " + updated + " member(s)!");
                return;
            }

            int reqId = ConsoleUtil.readInt("Enter Request ID to decide (0 to skip)", 0, 99999);
            if (reqId == 0) return;

            Map<String, Object> req = MembershipDAO.find(reqId);
            if (req == null) {
                ConsoleUtil.error("Request not found.");
                return;
            }

            int clubId = ((Number) req.get("clubId")).intValue();
            int studentId = ((Number) req.get("userId")).intValue();
            SecurityService.requireClubCoordinator(session, clubId);

            System.out.println("Decide on request #" + reqId + " for " + req.get("userName") + " -> " + req.get("clubName"));
            System.out.println("1. APPROVE | 2. REJECT | 0. CANCEL");
            int dec = ConsoleUtil.readInt("Choice", 0, 2);
            if (dec == 1) {
                MembershipDAO.setStatus(reqId, "APPROVED");
                NotificationDAO.push(studentId,
                    "Your membership request for '" + req.get("clubName") + "' was APPROVED by Club Head " + session.getName() + ".");
                AuditLogger.log("INFO", session.getEmail(), "MEMBERSHIP_APPROVED", "ReqID=" + reqId + ", ClubID=" + clubId);
                ConsoleUtil.success("Membership APPROVED! Student added to the club roster and notified.");
            } else if (dec == 2) {
                MembershipDAO.setStatus(reqId, "REJECTED");
                NotificationDAO.push(studentId,
                    "Your membership request for '" + req.get("clubName") + "' was REJECTED by the Club Head.");
                AuditLogger.log("INFO", session.getEmail(), "MEMBERSHIP_REJECTED", "ReqID=" + reqId + ", ClubID=" + clubId);
                ConsoleUtil.warn("Membership REJECTED and student notified.");
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Database error: " + e.getMessage());
        }
    }

    private static void manageClubRoster(SessionContext session) {
        ConsoleUtil.section("Approved Club Members Roster");
        try {
            Integer clubId = selectManagedClubId(session);
            if (clubId == null) return;
            Map<String, Object> club = ClubDAO.find(clubId);
            String clubName = club != null ? String.valueOf(club.get("name")) : ("Club #" + clubId);

            List<Map<String, Object>> members = MembershipDAO.listApprovedMembers(clubId);
            List<String> headers = List.of("User ID", "Student Name", "Email", "Roll No", "Joined At");
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> m : members) {
                rows.add(List.of(
                    String.valueOf(m.get("userId")),
                    String.valueOf(m.get("userName")),
                    String.valueOf(m.get("userEmail")),
                    String.valueOf(m.get("rollNo")),
                    String.valueOf(m.get("requestedAt"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);
            ConsoleUtil.info("Total approved members: " + members.size());

            if (members.isEmpty()) return;
            System.out.println("Actions: 1. Export Roster to CSV | 2. Remove a Member | 0. Back");
            int act = ConsoleUtil.readInt("Choice", 0, 2);
            if (act == 1) {
                Path out = FilePersistenceUtil.exportClubRosterCsv(clubId, clubName, members);
                AuditLogger.log("INFO", session.getEmail(), "EXPORT_CLUB_ROSTER_CSV", "ClubID=" + clubId + ", File=" + out);
                ConsoleUtil.success("Club roster exported to: " + out);
            } else if (act == 2) {
                int targetUserId = ConsoleUtil.readInt("Enter User ID to remove from club", 1, 99999);
                if (!ConsoleUtil.confirm("Remove User #" + targetUserId + " from " + clubName + "?")) return;
                if (MembershipDAO.removeMember(clubId, targetUserId)) {
                    NotificationDAO.push(targetUserId, "You were removed from the roster of '" + clubName + "'.");
                    AuditLogger.log("WARN", session.getEmail(), "MEMBER_REMOVED", "ClubID=" + clubId + ", UserID=" + targetUserId);
                    ConsoleUtil.success("Member removed from roster.");
                } else {
                    ConsoleUtil.error("Member not found in this club.");
                }
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException | IOException e) {
            ConsoleUtil.error("Error managing roster: " + e.getMessage());
        }
    }

    private static void manageClubAnnouncements(SessionContext session) {
        ConsoleUtil.section("Club Announcements & Notices");
        try {
            Integer clubId = selectManagedClubId(session);
            if (clubId == null) return;
            ConsoleUtil.printAnnouncements(AnnouncementDAO.listByClub(clubId, 10));

            if (!ConsoleUtil.confirm("Post a new announcement for this club?")) return;
            String title = ConsoleUtil.readValidated("Announcement Title",
                raw -> ValidationUtil.validateText(raw, "Title", 3, 150));
            String msg = ConsoleUtil.readValidated("Message",
                raw -> ValidationUtil.validateText(raw, "Message", 5, 1000));
            long id = AnnouncementDAO.create(clubId, session.getUserId(), title, msg);
            AuditLogger.log("INFO", session.getEmail(), "CLUB_ANNOUNCEMENT_POSTED", "ClubID=" + clubId + ", AnnID=" + id);
            ConsoleUtil.success("Announcement #" + id + " published!");
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to manage announcements: " + e.getMessage());
        }
    }

    private static void createClubEvent(SessionContext session) {
        ConsoleUtil.section("Host a New Event / Workshop");
        try {
            Integer clubId = selectManagedClubId(session);
            if (clubId == null) return;

            String title = ConsoleUtil.readValidated("Event Title",
                raw -> ValidationUtil.validateText(raw, "Event Title", 3, 200));
            String category = ConsoleUtil.readValidated("Category (Workshop/Cultural/Technical/Competition)",
                raw -> ValidationUtil.validateText(raw, "Category", 2, 100));
            LocalDate eventDate = ConsoleUtil.readValidated("Event Date (YYYY-MM-DD)",
                raw -> ValidationUtil.validateIsoDate(raw, false));
            String eventTime = ConsoleUtil.readValidated("Event Time (e.g. 10:00 AM - 01:00 PM)",
                raw -> ValidationUtil.validateText(raw, "Event Time", 3, 60));
            String venue = ConsoleUtil.readValidated("Venue (Building / Hall)",
                raw -> ValidationUtil.validateText(raw, "Venue", 2, 200));
            int capacity = ConsoleUtil.readInt("Max Seat Capacity (0 for unlimited)", 0, 50000);
            String desc = ConsoleUtil.readValidated("Event Agenda / Description",
                raw -> ValidationUtil.validateText(raw, "Description", 5, 1000));

            long id = EventDAO.create(clubId, title, category, eventDate.toString(), eventTime, venue, capacity, desc, "");
            AuditLogger.log("INFO", session.getEmail(), "EVENT_CREATED", "EventID=" + id + ", ClubID=" + clubId);
            ConsoleUtil.success("Event created successfully! Event ID: #" + id + " [Status: OPEN]");
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Database error while creating event: " + e.getMessage());
        }
    }

    private static void manageClubEvents(SessionContext session) {
        ConsoleUtil.section("My Club Events");
        try {
            List<Map<String, Object>> myClubs = ClubDAO.listByCoordinator(session.getUserId());
            if (myClubs.isEmpty()) {
                ConsoleUtil.warn("You do not lead any clubs.");
                return;
            }

            for (Map<String, Object> c : myClubs) {
                int clubId = ((Number) c.get("id")).intValue();
                System.out.println(ConsoleUtil.BOLD + "Events for Club: " + c.get("name") + ConsoleUtil.RESET);
                ConsoleUtil.printEventsTable(EventDAO.list(clubId, "ALL"), false);
            }

            System.out.println("Actions: 1. Close Event (DONE) | 2. Re-Open Event | 3. Edit Event | 4. Cancel Event | 0. Back");
            int act = ConsoleUtil.readInt("Select", 0, 4);
            if (act == 0) return;

            int evId = ConsoleUtil.readInt("Enter Event ID", 1, 99999);
            SecurityService.requireEventCoordinator(session, evId);
            Map<String, Object> ev = EventDAO.find(evId);
            if (ev == null) {
                ConsoleUtil.error("Event #" + evId + " not found.");
                return;
            }

            switch (act) {
                case 1 -> {
                    EventDAO.setStatus(evId, "DONE");
                    AuditLogger.log("INFO", session.getEmail(), "EVENT_CLOSED", "EventID=" + evId);
                    ConsoleUtil.success("Event #" + evId + " marked as DONE.");
                }
                case 2 -> {
                    EventDAO.setStatus(evId, "OPEN");
                    AuditLogger.log("INFO", session.getEmail(), "EVENT_REOPENED", "EventID=" + evId);
                    ConsoleUtil.success("Event #" + evId + " marked as OPEN.");
                }
                case 3 -> {
                    String title = ConsoleUtil.readOptionalString("Title", String.valueOf(ev.get("title")));
                    String cat = ConsoleUtil.readOptionalString("Category", String.valueOf(ev.get("category")));
                    String dateStr = ConsoleUtil.readOptionalString("Date (YYYY-MM-DD)", String.valueOf(ev.get("eventDate")));
                    try {
                        ValidationUtil.validateIsoDate(dateStr, true);
                    } catch (Exception ve) {
                        ConsoleUtil.error(ve.getMessage());
                        return;
                    }
                    String time = ConsoleUtil.readOptionalString("Time", String.valueOf(ev.get("eventTime")));
                    String venue = ConsoleUtil.readOptionalString("Venue", String.valueOf(ev.get("venue")));
                    int cap = ConsoleUtil.readInt("Max Capacity (current: " + ev.get("capacity") + ")", 0, 50000);
                    String desc = ConsoleUtil.readOptionalString("Description", String.valueOf(ev.get("description")));
                    EventDAO.update(evId, title, cat, dateStr, time, venue, cap, desc, "");
                    AuditLogger.log("INFO", session.getEmail(), "EVENT_UPDATED", "EventID=" + evId);
                    ConsoleUtil.success("Event #" + evId + " updated successfully.");
                }
                case 4 -> {
                    if (ConsoleUtil.confirm("Cancel event '" + ev.get("title") + "'?")) {
                        EventDAO.setStatus(evId, "CANCELLED");
                        List<Map<String, Object>> attendees = BookingDAO.forEvent(evId);
                        for (Map<String, Object> a : attendees) {
                            NotificationDAO.push(((Number) a.get("userId")).intValue(),
                                "Event '" + ev.get("title") + "' has been CANCELLED by the club.");
                        }
                        AuditLogger.log("WARN", session.getEmail(), "EVENT_CANCELLED", "EventID=" + evId);
                        ConsoleUtil.warn("Event #" + evId + " marked as CANCELLED and booked students notified.");
                    }
                }
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Error managing events: " + e.getMessage());
        }
    }

    private static void viewEventAttendeesAndWaitlist(SessionContext session) {
        ConsoleUtil.section("Event Attendee Bookings & Waitlist");
        int eventId = ConsoleUtil.readInt("Enter Event ID", 1, 99999);

        try {
            SecurityService.requireEventCoordinator(session, eventId);
            List<Map<String, Object>> attendees = BookingDAO.forEvent(eventId);
            List<String> headers = List.of("Ticket ID", "Student Name", "Email", "Roll No", "Booked At", "Attendance");
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> a : attendees) {
                String att = (a.get("attendanceStatus") != null) ? "[" + a.get("attendanceStatus") + "]" : "[NOT MARKED]";
                rows.add(List.of(
                    String.valueOf(a.get("id")),
                    String.valueOf(a.get("userName")),
                    String.valueOf(a.get("userEmail")),
                    String.valueOf(a.get("rollNo")),
                    String.valueOf(a.get("bookedAt")),
                    att
                ));
            }
            ConsoleUtil.printTable(headers, rows);
            ConsoleUtil.info("Total booked students: " + attendees.size());

            List<Map<String, Object>> waitlist = WaitlistDAO.listByEvent(eventId);
            if (!waitlist.isEmpty()) {
                System.out.println(ConsoleUtil.BOLD + "\nFIFO Event Waitlist (" + waitlist.size() + " waiting):" + ConsoleUtil.RESET);
                List<List<String>> wRows = new ArrayList<>();
                int pos = 1;
                for (Map<String, Object> w : waitlist) {
                    wRows.add(List.of(
                        "#" + pos++,
                        String.valueOf(w.get("userName")),
                        String.valueOf(w.get("rollNo")),
                        String.valueOf(w.get("joinedAt"))
                    ));
                }
                ConsoleUtil.printTable(List.of("Queue Pos", "Student Name", "Roll No", "Joined At"), wRows);
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Error reading attendees: " + e.getMessage());
        }
    }

    private static void markAttendance(SessionContext session) {
        ConsoleUtil.section("Mark Student Attendance");
        int bookingId = ConsoleUtil.readInt("Enter Ticket ID from attendee list", 1, 99999);

        try {
            SecurityService.requireBookingCoordinator(session, bookingId);
            Map<String, Object> b = BookingDAO.find(bookingId);
            if (b == null) {
                ConsoleUtil.error("Ticket pass not found.");
                return;
            }

            System.out.println("Student : " + b.get("userName") + " (" + b.get("rollNo") + ")");
            System.out.println("Event   : " + b.get("eventTitle"));
            System.out.println("Current : " + (b.get("attendanceStatus") != null ? b.get("attendanceStatus") : "NOT MARKED"));

            System.out.println("1. Mark PRESENT | 2. Mark ABSENT | 0. Cancel");
            int choice = ConsoleUtil.readInt("Option", 0, 2);
            if (choice == 1) {
                AttendanceDAO.mark(bookingId, "PRESENT");
                AuditLogger.log("INFO", session.getEmail(), "ATTENDANCE_MARKED", "TicketID=" + bookingId + ", PRESENT");
                ConsoleUtil.success("Attendance recorded as PRESENT.");
            } else if (choice == 2) {
                AttendanceDAO.mark(bookingId, "ABSENT");
                AuditLogger.log("INFO", session.getEmail(), "ATTENDANCE_MARKED", "TicketID=" + bookingId + ", ABSENT");
                ConsoleUtil.warn("Attendance recorded as ABSENT.");
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to record attendance: " + e.getMessage());
        }
    }

    private static void viewAttendanceAndFeedbackStats(SessionContext session) {
        ConsoleUtil.section("My Clubs Attendance & Feedback Analytics");
        try {
            List<Map<String, Object>> myClubs = ClubDAO.listByCoordinator(session.getUserId());
            if (myClubs.isEmpty()) {
                ConsoleUtil.warn("You do not lead any clubs.");
                return;
            }
            List<Map<String, Object>> scopedSummary = new ArrayList<>();
            for (Map<String, Object> c : myClubs) {
                int clubId = ((Number) c.get("id")).intValue();
                scopedSummary.addAll(AttendanceDAO.summaryByEvent(clubId));
            }
            ConsoleUtil.printAttendanceSummaryTable(scopedSummary);

            int eventId = ConsoleUtil.readInt("Enter Event ID to inspect feedback reviews (0 to skip)", 0, 99999);
            if (eventId > 0) {
                SecurityService.requireEventCoordinator(session, eventId);
                Map<String, Object> rating = FeedbackDAO.getEventRatingSummary(eventId);
                System.out.println("Rating Summary: " + rating.get("avgRating") + "/5.0 across " + rating.get("reviewCount") + " review(s)");
                for (Map<String, Object> f : FeedbackDAO.listForEvent(eventId)) {
                    System.out.println("  [" + f.get("rating") + "/5] " + f.get("userName") + ": " + f.get("comment"));
                }
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Error reading analytics: " + e.getMessage());
        }
    }

    private static void exportAttendeesCsv(SessionContext session) {
        ConsoleUtil.section("Export Event Attendee Roster (CSV)");
        int eventId = ConsoleUtil.readInt("Enter Event ID to export", 1, 99999);
        try {
            SecurityService.requireEventCoordinator(session, eventId);
            Map<String, Object> ev = EventDAO.find(eventId);
            if (ev == null) {
                ConsoleUtil.error("Event not found.");
                return;
            }
            List<Map<String, Object>> attendees = BookingDAO.forEvent(eventId);
            Path out = FilePersistenceUtil.exportAttendeesCsv(eventId, String.valueOf(ev.get("title")), attendees);
            AuditLogger.log("INFO", session.getEmail(), "EXPORT_ATTENDEES_CSV", "EventID=" + eventId + ", File=" + out);
            ConsoleUtil.success("Exported " + attendees.size() + " attendee records to: " + out.toString());
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException | IOException e) {
            ConsoleUtil.error("Export failed: " + e.getMessage());
        }
    }
}
