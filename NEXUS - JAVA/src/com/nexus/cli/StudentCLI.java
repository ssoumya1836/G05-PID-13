package com.nexus.cli;

import com.nexus.dao.*;
import com.nexus.exception.AuthorizationException;
import com.nexus.model.EventSummary;
import com.nexus.model.Role;
import com.nexus.model.SessionContext;
import com.nexus.security.SecurityService;
import com.nexus.service.StreamReportService;
import com.nexus.util.AuditLogger;
import com.nexus.util.DBUtil;
import com.nexus.util.FilePersistenceUtil;
import com.nexus.util.ValidationUtil;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;

/**
 * StudentCLI — Student Activities, Club Memberships, Waitlist, Ratings, Notifications & Pass Booking.
 */
public class StudentCLI {

    public static void showMenu(SessionContext session) {
        try {
            SecurityService.requireRole(session, Role.STUDENT);
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
            return;
        }

        int userId = session.getUserId();
        while (true) {
            int unreadCount = 0;
            try {
                unreadCount = NotificationDAO.countUnread(userId);
            } catch (SQLException ignored) {}

            ConsoleUtil.section("Student Portal — " + session.getName() + " (" + session.getRollNo() + ")");
            if (unreadCount > 0) {
                ConsoleUtil.info("You have " + unreadCount + " unread notification(s) [Option 14].");
            }
            System.out.println("  1. My Profile");
            System.out.println("  2. Explore Chitkara Clubs (Directory & Search)");
            System.out.println("  3. View Club Details & Head of Club Info");
            System.out.println("  4. Request Club Membership");
            System.out.println("  5. View My Club Memberships (Status Roster)");
            System.out.println("  6. Browse Campus Events & Workshops");
            System.out.println("  7. View Event Details, Seats & Ratings");
            System.out.println("  8. Book Seat / Event Ticket Pass (or Join Waitlist)");
            System.out.println("  9. View My Booked Passes & Attendance History");
            System.out.println(" 10. Cancel My Booking (Auto-Promotes Waitlist)");
            System.out.println(" 11. Search & Filter Events (Stream API)");
            System.out.println(" 12. Withdraw Pending Club Request");
            System.out.println(" 13. Export My Event Pass (.txt) / Activity Summary");
            System.out.println(" 14. My Notifications Center (" + unreadCount + " unread)");
            System.out.println(" 15. My Event Waitlist Manager");
            System.out.println(" 16. Rate & Review Events / View Feedback");
            System.out.println(" 17. Campus & Club Notice Board (Announcements)");
            System.out.println(" 18. Change My Password");
            System.out.println("  0. Sign Out / Return to Main Menu");

            int choice = ConsoleUtil.readInt("Select option", 0, 18);
            switch (choice) {
                case 1 -> showProfile(session);
                case 2 -> exploreClubs();
                case 3 -> viewClubDetails();
                case 4 -> requestMembership(session);
                case 5 -> viewMyMemberships(userId);
                case 6 -> browseEvents();
                case 7 -> viewEventDetails();
                case 8 -> bookEventPass(session);
                case 9 -> viewMyBookings(userId);
                case 10 -> cancelBooking(session);
                case 11 -> searchFilterEventsStream();
                case 12 -> withdrawPendingMembership(session);
                case 13 -> exportMenu(session);
                case 14 -> notificationsCenter(session);
                case 15 -> waitlistManager(session);
                case 16 -> eventFeedbackMenu(session);
                case 17 -> viewAnnouncements();
                case 18 -> AuthCLI.changePassword(session);
                case 0 -> {
                    ConsoleUtil.info("Logged out successfully.");
                    return;
                }
            }
            ConsoleUtil.pause();
        }
    }

    private static void showProfile(SessionContext session) {
        ConsoleUtil.section("Student Digital ID & Profile");
        System.out.println("Session   : #" + session.getSessionId() + " (Signed in: " + session.getFormattedLoginTime() + ")");
        System.out.println("User ID   : #" + session.getUserId());
        System.out.println("Name      : " + session.getName());
        System.out.println("Email     : " + session.getEmail());
        System.out.println("Roll No   : " + session.getRollNo());
        System.out.println("Role      : [" + session.getRole() + "]");
    }

    private static void exploreClubs() {
        ConsoleUtil.section("Chitkara University Clubs Directory");
        System.out.println("Filter options: 1. All Clubs | 2. OSA Societies | 3. OSL Clubs | 4. Search Keyword");
        int opt = ConsoleUtil.readInt("Choice", 1, 4);

        try {
            List<Map<String, Object>> clubs = switch (opt) {
                case 1 -> ClubDAO.list();
                case 2 -> ClubDAO.search(null, "OSA", null);
                case 3 -> ClubDAO.search(null, "OSL", null);
                default -> {
                    String kw = ConsoleUtil.readRequiredString("Enter search keyword (name/category/head)");
                    yield ClubDAO.search(kw, null, null);
                }
            };
            ConsoleUtil.printClubsTable(clubs, false);
            ConsoleUtil.info("Showing " + clubs.size() + " clubs.");
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to fetch clubs: " + e.getMessage());
        }
    }

    private static void viewClubDetails() {
        int id = ConsoleUtil.readInt("Enter Club ID", 1, 99999);
        try {
            Map<String, Object> c = ClubDAO.find(id);
            if (c == null) {
                ConsoleUtil.error("No club found with ID #" + id);
                return;
            }
            ConsoleUtil.printClubDetails(c);
            List<Map<String, Object>> notices = AnnouncementDAO.listByClub(id, 5);
            if (!notices.isEmpty()) {
                System.out.println(ConsoleUtil.BOLD + "\nRecent Club Announcements:" + ConsoleUtil.RESET);
                ConsoleUtil.printAnnouncements(notices);
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Error loading club details: " + e.getMessage());
        }
    }

    private static void requestMembership(SessionContext session) {
        ConsoleUtil.section("Join a Student Club");
        int clubId = ConsoleUtil.readInt("Enter Club ID you want to join", 1, 99999);

        try {
            Map<String, Object> club = ClubDAO.find(clubId);
            if (club == null) {
                ConsoleUtil.error("Club not found with ID #" + clubId);
                return;
            }

            System.out.println("Club         : " + club.get("name") + " (" + club.get("source") + ")");
            System.out.println("Head of Club : " + (club.get("headName") != null ? club.get("headName") : "Assigned Coordinator"));
            if (!ConsoleUtil.confirm("Submit membership request for Club Head approval?")) return;

            long reqId = MembershipDAO.request(session.getUserId(), clubId);
            if (reqId > 0) {
                AuditLogger.log("INFO", session.getEmail(), "MEMBERSHIP_REQUEST", "ClubID=" + clubId + ", ReqID=" + reqId);
                ConsoleUtil.success("Membership request #" + reqId + " submitted! Status is PENDING Club Head approval.");
            }
        } catch (SQLException e) {
            if (DBUtil.isDuplicate(e)) {
                ConsoleUtil.warn("You have already requested or are already a member of this club.");
            } else {
                ConsoleUtil.error("Database error: " + e.getMessage());
            }
        }
    }

    private static void viewMyMemberships(int userId) {
        ConsoleUtil.section("My Club Memberships");
        try {
            List<Map<String, Object>> list = MembershipDAO.mine(userId);
            List<String> headers = List.of("Request ID", "Club Name", "Office", "Status", "Requested At");
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> m : list) {
                rows.add(List.of(
                    String.valueOf(m.get("id")),
                    String.valueOf(m.get("clubName")),
                    String.valueOf(m.get("clubSource")),
                    "[" + m.get("status") + "]",
                    String.valueOf(m.get("requestedAt"))
                ));
            }
            ConsoleUtil.printTable(headers, rows);
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load memberships: " + e.getMessage());
        }
    }

    private static void withdrawPendingMembership(SessionContext session) {
        ConsoleUtil.section("Withdraw Pending Club Request");
        int reqId = ConsoleUtil.readInt("Enter Request ID to withdraw", 1, 99999);
        try {
            Map<String, Object> req = SecurityService.requirePendingMembershipOwner(session, reqId);
            if (!ConsoleUtil.confirm("Withdraw your pending request for '" + req.get("clubName") + "'?")) return;

            if (MembershipDAO.withdrawPending(reqId, session.getUserId())) {
                AuditLogger.log("INFO", session.getEmail(), "MEMBERSHIP_WITHDRAWN", "ReqID=" + reqId);
                ConsoleUtil.success("Membership request #" + reqId + " withdrawn.");
            } else {
                ConsoleUtil.error("Could not withdraw request #" + reqId + ".");
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Database error: " + e.getMessage());
        }
    }

    private static void browseEvents() {
        ConsoleUtil.section("Happening On Campus — Workshops & Events");
        try {
            List<Map<String, Object>> events = EventDAO.list(null, "OPEN");
            ConsoleUtil.printEventsTable(events, true);
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to fetch events: " + e.getMessage());
        }
    }

    private static void searchFilterEventsStream() {
        ConsoleUtil.section("Smart Event Filter (Java Stream API)");
        String keyword = ConsoleUtil.readString("Keyword (title/club/category/venue, or Enter for all)");
        boolean onlyAvailable = ConsoleUtil.confirm("Show only events with available seats?");
        System.out.println("Sort by: 1. Event Date | 2. Most Popular (Bookings)");
        int sortOpt = ConsoleUtil.readInt("Choice", 1, 2);

        try {
            List<EventSummary> all = StreamReportService.toEventSummaries(EventDAO.list(null, "OPEN"));
            List<EventSummary> filtered = StreamReportService.filterAndSortEvents(
                all, keyword, onlyAvailable, sortOpt == 2);

            List<String> headers = List.of("ID", "Event Title", "Club", "Category", "Date", "Venue", "Seats");
            List<List<String>> rows = new ArrayList<>();
            for (EventSummary ev : filtered) {
                String seats = (ev.getCapacity() == 0)
                    ? "Unlimited"
                    : ev.getRemainingSeats() + "/" + ev.getCapacity();
                rows.add(List.of(
                    String.valueOf(ev.getId()),
                    ev.getTitle(),
                    ev.getClubName(),
                    ev.getCategory(),
                    ev.getEventDate(),
                    ev.getVenue(),
                    seats
                ));
            }
            ConsoleUtil.printTable(headers, rows);
            ConsoleUtil.info("Stream matched " + filtered.size() + " of " + all.size() + " open events.");
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to filter events: " + e.getMessage());
        }
    }

    private static void viewEventDetails() {
        int id = ConsoleUtil.readInt("Enter Event ID", 1, 99999);
        try {
            Map<String, Object> ev = EventDAO.find(id);
            if (ev == null) {
                ConsoleUtil.error("Event not found with ID #" + id);
                return;
            }
            Map<String, Object> rating = FeedbackDAO.getEventRatingSummary(id);
            int waitCount = WaitlistDAO.countForEvent(id);

            ConsoleUtil.section("Event Details: " + ev.get("title"));
            System.out.println("ID          : #" + ev.get("id"));
            System.out.println("Host Club   : " + (ev.get("clubName") != null ? ev.get("clubName") : "Campus-Wide"));
            System.out.println("Category    : " + ev.get("category"));
            System.out.println("Date & Time : " + ev.get("eventDate") + " at " + ev.get("eventTime"));
            System.out.println("Venue       : " + ev.get("venue"));
            int cap = ((Number) ev.get("capacity")).intValue();
            int booked = ((Number) ev.get("bookedCount")).intValue();
            System.out.println("Capacity    : " + (cap == 0 ? "Unlimited" : Math.max(0, cap - booked) + " spots remaining out of " + cap));
            System.out.println("Waitlist    : " + waitCount + " student(s) waiting");
            System.out.println("Rating      : " + rating.get("avgRating") + "/5.0 (" + rating.get("reviewCount") + " review(s))");
            System.out.println("Status      : [" + ev.get("status") + "]");
            System.out.println("Description : " + ev.get("description"));
        } catch (SQLException e) {
            ConsoleUtil.error("Error reading event: " + e.getMessage());
        }
    }

    private static void bookEventPass(SessionContext session) {
        ConsoleUtil.section("Book Event Seat / Ticket Pass");
        int eventId = ConsoleUtil.readInt("Enter Event ID to book", 1, 99999);

        try {
            Map<String, Object> ev = EventDAO.find(eventId);
            if (ev == null) {
                ConsoleUtil.error("Event not found with ID #" + eventId);
                return;
            }

            if (!"OPEN".equalsIgnoreCase((String) ev.get("status"))) {
                ConsoleUtil.error("Cannot book: this event is marked as " + ev.get("status") + ".");
                return;
            }

            if (BookingDAO.exists(session.getUserId(), eventId)) {
                ConsoleUtil.warn("You already hold a confirmed ticket pass for this event.");
                return;
            }

            int cap = ((Number) ev.get("capacity")).intValue();
            int booked = ((Number) ev.get("bookedCount")).intValue();
            if (cap > 0 && booked >= cap) {
                ConsoleUtil.warn("This event is currently FULL (" + booked + "/" + cap + " seats booked).");
                if (WaitlistDAO.isWaitlisted(session.getUserId(), eventId)) {
                    ConsoleUtil.info("You are already on the waitlist for this event.");
                    return;
                }
                if (ConsoleUtil.confirm("Would you like to join the FIFO Event Waitlist (auto-promotes on cancellation)?")) {
                    long wid = WaitlistDAO.join(session.getUserId(), eventId);
                    AuditLogger.log("INFO", session.getEmail(), "WAITLIST_JOINED", "EventID=" + eventId + ", WaitID=" + wid);
                    ConsoleUtil.success("Added to waitlist! You will be auto-promoted & notified if a seat opens.");
                }
                return;
            }

            System.out.println("Confirm booking for: " + ev.get("title") + " on " + ev.get("eventDate") + " at " + ev.get("venue"));
            if (!ConsoleUtil.confirm("Proceed with seat reservation?")) return;

            long bookingId = BookingDAO.book(session.getUserId(), eventId);
            AuditLogger.log("INFO", session.getEmail(), "BOOKING_CREATED", "EventID=" + eventId + ", TicketID=" + bookingId);
            ConsoleUtil.success("Seat booked successfully! Ticket ID: #" + bookingId);
            ConsoleUtil.info("Your pass is registered. Show this ID at the venue for attendance check-in.");
        } catch (IllegalStateException e) {
            ConsoleUtil.error("Booking rejected: " + e.getMessage());
            try {
                if (!WaitlistDAO.isWaitlisted(session.getUserId(), eventId)
                        && ConsoleUtil.confirm("Join the Event Waitlist instead?")) {
                    WaitlistDAO.join(session.getUserId(), eventId);
                    ConsoleUtil.success("Joined event waitlist.");
                }
            } catch (SQLException ignored) {}
        } catch (SQLException e) {
            if (DBUtil.isDuplicate(e)) {
                ConsoleUtil.warn("You have already booked a pass for this event.");
            } else {
                ConsoleUtil.error("Database transaction error: " + e.getMessage());
            }
        }
    }

    private static void viewMyBookings(int userId) {
        ConsoleUtil.section("My Booked Passes & Attendance History");
        try {
            List<Map<String, Object>> bookings = BookingDAO.mine(userId);
            List<String> headers = List.of("Ticket ID", "Event ID", "Event Title", "Date", "Venue", "Attendance Status");
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> b : bookings) {
                String att = (b.get("attendanceStatus") != null) ? "[" + b.get("attendanceStatus") + "]" : "[UNMARKED]";
                rows.add(List.of(
                    String.valueOf(b.get("id")),
                    String.valueOf(b.get("eventId")),
                    String.valueOf(b.get("eventTitle")),
                    String.valueOf(b.get("eventDate")),
                    String.valueOf(b.get("venue")),
                    att
                ));
            }
            ConsoleUtil.printTable(headers, rows);
        } catch (SQLException e) {
            ConsoleUtil.error("Error retrieving bookings: " + e.getMessage());
        }
    }

    private static void cancelBooking(SessionContext session) {
        ConsoleUtil.section("Cancel Event Booking");
        int bookingId = ConsoleUtil.readInt("Enter Ticket ID to cancel", 1, 99999);

        try {
            Map<String, Object> b = SecurityService.requireBookingOwner(session, bookingId);
            if (!ConsoleUtil.confirm("Are you sure you want to cancel your seat for '" + b.get("eventTitle") + "'?")) return;

            BookingDAO.CancelResult res = BookingDAO.cancelAndPromoteWaitlist(bookingId);
            if (res.cancelled) {
                AuditLogger.log("INFO", session.getEmail(), "BOOKING_CANCELLED", "TicketID=" + bookingId);
                ConsoleUtil.success("Booking cancelled. The seat has been released.");
                if (res.promotedUserId != null) {
                    NotificationDAO.push(res.promotedUserId,
                        "Good news! A seat opened up and you were auto-promoted from the waitlist for '" +
                        res.eventTitle + "' (Ticket #" + res.promotedBookingId + ").");
                    AuditLogger.log("INFO", "SYSTEM", "WAITLIST_PROMOTED",
                        "UserID=" + res.promotedUserId + ", TicketID=" + res.promotedBookingId);
                    ConsoleUtil.info("Next student on the waitlist was automatically promoted & notified!");
                }
            } else {
                ConsoleUtil.error("Failed to cancel booking.");
            }
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUtil.error("Database error: " + e.getMessage());
        }
    }

    private static void exportMenu(SessionContext session) {
        ConsoleUtil.section("Export Student Pass or Activity Summary");
        System.out.println("1. Export Official Event Ticket Pass (.txt) | 2. Export Co-Curricular Activity Summary (.txt) | 0. Back");
        int opt = ConsoleUtil.readInt("Choice", 0, 2);
        if (opt == 1) {
            exportDigitalPass(session);
        } else if (opt == 2) {
            try {
                List<Map<String, Object>> memberships = MembershipDAO.mine(session.getUserId());
                List<Map<String, Object>> bookings = BookingDAO.mine(session.getUserId());
                int feedbackCount = FeedbackDAO.listByUser(session.getUserId()).size();
                Path out = FilePersistenceUtil.exportStudentActivitySummary(session, memberships, bookings, feedbackCount);
                AuditLogger.log("INFO", session.getEmail(), "ACTIVITY_SUMMARY_EXPORTED", "File=" + out);
                ConsoleUtil.success("Activity summary saved to: " + out);
            } catch (SQLException | IOException e) {
                ConsoleUtil.error("Failed to export activity summary: " + e.getMessage());
            }
        }
    }

    private static void exportDigitalPass(SessionContext session) {
        int bookingId = ConsoleUtil.readInt("Enter your Ticket ID", 1, 99999);
        try {
            Map<String, Object> booking = SecurityService.requireBookingOwner(session, bookingId);
            Path out = FilePersistenceUtil.exportStudentTicketPass(session, booking);
            AuditLogger.log("INFO", session.getEmail(), "PASS_EXPORTED", "TicketID=" + bookingId + ", File=" + out);
            ConsoleUtil.success("Event pass saved to: " + out.toString());
        } catch (AuthorizationException e) {
            ConsoleUtil.error(e.getMessage());
        } catch (SQLException | IOException e) {
            ConsoleUtil.error("Failed to export pass: " + e.getMessage());
        }
    }

    private static void notificationsCenter(SessionContext session) {
        ConsoleUtil.section("My Notifications Center");
        try {
            List<Map<String, Object>> list = NotificationDAO.listForUser(session.getUserId(), false);
            if (list.isEmpty()) {
                ConsoleUtil.info("You have no notifications.");
                return;
            }
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> n : list) {
                boolean read = Boolean.TRUE.equals(n.get("isRead")) || Integer.valueOf(1).equals(n.get("isRead"));
                rows.add(List.of(
                    String.valueOf(n.get("id")),
                    read ? "READ" : "[NEW]",
                    String.valueOf(n.get("message")),
                    String.valueOf(n.get("createdAt"))
                ));
            }
            ConsoleUtil.printTable(List.of("ID", "Status", "Notification", "Time"), rows);
            if (ConsoleUtil.confirm("Mark all notifications as read?")) {
                int marked = NotificationDAO.markAllRead(session.getUserId());
                ConsoleUtil.success("Marked " + marked + " notification(s) as read.");
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load notifications: " + e.getMessage());
        }
    }

    private static void waitlistManager(SessionContext session) {
        ConsoleUtil.section("My Event Waitlists");
        try {
            List<Map<String, Object>> list = WaitlistDAO.listByUser(session.getUserId());
            if (list.isEmpty()) {
                ConsoleUtil.info("You are not currently waitlisted for any events.");
                return;
            }
            List<List<String>> rows = new ArrayList<>();
            for (Map<String, Object> w : list) {
                rows.add(List.of(
                    String.valueOf(w.get("eventId")),
                    String.valueOf(w.get("eventTitle")),
                    String.valueOf(w.get("eventDate")),
                    String.valueOf(w.get("venue")),
                    String.valueOf(w.get("joinedAt"))
                ));
            }
            ConsoleUtil.printTable(List.of("Event ID", "Event Title", "Date", "Venue", "Joined Waitlist At"), rows);
            int evId = ConsoleUtil.readInt("Enter Event ID to leave waitlist (0 to skip)", 0, 99999);
            if (evId > 0) {
                if (WaitlistDAO.leave(session.getUserId(), evId)) {
                    AuditLogger.log("INFO", session.getEmail(), "WAITLIST_LEFT", "EventID=" + evId);
                    ConsoleUtil.success("Removed from waitlist for Event #" + evId + ".");
                } else {
                    ConsoleUtil.error("You are not on the waitlist for Event #" + evId + ".");
                }
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to manage waitlist: " + e.getMessage());
        }
    }

    private static void eventFeedbackMenu(SessionContext session) {
        ConsoleUtil.section("Event Feedback & Ratings");
        System.out.println("1. Rate & Review an Event I Booked | 2. View Reviews for an Event | 0. Back");
        int opt = ConsoleUtil.readInt("Choice", 0, 2);
        if (opt == 0) return;

        try {
            if (opt == 1) {
                int eventId = ConsoleUtil.readInt("Enter Event ID to review", 1, 99999);
                if (!BookingDAO.exists(session.getUserId(), eventId)) {
                    ConsoleUtil.error("You can only review events you have booked/attended.");
                    return;
                }
                int rating = ConsoleUtil.readInt("Rating (1 = Poor, 5 = Excellent)", 1, 5);
                String comment = ConsoleUtil.readValidated("Write short review comment",
                    raw -> ValidationUtil.validateText(raw, "Review comment", 3, 500));
                FeedbackDAO.submit(session.getUserId(), eventId, rating, comment);
                AuditLogger.log("INFO", session.getEmail(), "FEEDBACK_SUBMITTED", "EventID=" + eventId + ", Rating=" + rating);
                ConsoleUtil.success("Thank you! Your " + rating + "/5 review has been saved.");
            } else {
                int eventId = ConsoleUtil.readInt("Enter Event ID", 1, 99999);
                Map<String, Object> summary = FeedbackDAO.getEventRatingSummary(eventId);
                System.out.println("Average Rating: " + summary.get("avgRating") + "/5.0 (" + summary.get("reviewCount") + " reviews)");
                for (Map<String, Object> f : FeedbackDAO.listForEvent(eventId)) {
                    System.out.println("  [" + f.get("rating") + "/5] " + f.get("userName") + ": " + f.get("comment"));
                }
            }
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to process feedback: " + e.getMessage());
        }
    }

    private static void viewAnnouncements() {
        ConsoleUtil.section("Campus & Club Notice Board");
        try {
            ConsoleUtil.printAnnouncements(AnnouncementDAO.listRecent(15));
        } catch (SQLException e) {
            ConsoleUtil.error("Failed to load announcements: " + e.getMessage());
        }
    }
}
