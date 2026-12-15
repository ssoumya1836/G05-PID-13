package com.nexus.util;

import com.nexus.model.SessionContext;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * FilePersistenceUtil — Handles structured CSV and printable pass exports using Java NIO & Streams.
 * Enforces CSV formula neutralization and safe path sanitization.
 */
public final class FilePersistenceUtil {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static Path exportDir = Paths.get("exports");

    private FilePersistenceUtil() {}

    public static void setExportDir(Path customDir) {
        exportDir = customDir;
    }

    public static Path getExportDir() {
        return exportDir;
    }

    /** Exports a student's confirmed event booking ticket pass to a clean .txt file. */
    public static Path exportStudentTicketPass(SessionContext session, Map<String, Object> booking)
            throws IOException {
        Files.createDirectories(exportDir);
        int bookingId = ((Number) booking.get("id")).intValue();
        String fileName = ValidationUtil.sanitizeFileName("pass_ticket_" + bookingId + ".txt");
        Path out = exportDir.resolve(fileName);

        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("============================================================");
            bw.newLine();
            bw.write("            NEXUS CAMPUS — OFFICIAL EVENT PASS");
            bw.newLine();
            bw.write("============================================================");
            bw.newLine();
            bw.write("Ticket ID   : #" + bookingId);
            bw.newLine();
            bw.write("Holder Name : " + session.getName() + " (" + session.getRollNo() + ")");
            bw.newLine();
            bw.write("Email       : " + session.getEmail());
            bw.newLine();
            bw.write("Event       : " + booking.get("eventTitle"));
            bw.newLine();
            bw.write("Host Club   : " + (booking.get("clubName") != null ? booking.get("clubName") : "Campus-Wide"));
            bw.newLine();
            bw.write("Date & Time : " + booking.get("eventDate") + " at " + booking.get("eventTime"));
            bw.newLine();
            bw.write("Venue       : " + booking.get("venue"));
            bw.newLine();
            bw.write("Attendance  : " + (booking.get("attendanceStatus") != null ? booking.get("attendanceStatus") : "UNMARKED"));
            bw.newLine();
            bw.write("Booked At   : " + booking.get("bookedAt"));
            bw.newLine();
            bw.write("Exported On : " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            bw.newLine();
            bw.write("============================================================");
            bw.newLine();
        }
        return out;
    }

    /** Exports an event's attendee list to a sanitized CSV file. */
    public static Path exportAttendeesCsv(int eventId, String eventTitle, List<Map<String, Object>> attendees)
            throws IOException {
        Files.createDirectories(exportDir);
        String stamp = LocalDateTime.now().format(FILE_TS);
        String fileName = ValidationUtil.sanitizeFileName("event_" + eventId + "_attendees_" + stamp + ".csv");
        Path out = exportDir.resolve(fileName);

        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("TicketID,EventID,EventTitle,StudentName,Email,RollNo,BookedAt,AttendanceStatus");
            bw.newLine();
            for (Map<String, Object> a : attendees) {
                String att = a.get("attendanceStatus") != null ? String.valueOf(a.get("attendanceStatus")) : "UNMARKED";
                String row = String.join(",",
                    ValidationUtil.sanitizeCsvField(a.get("id")),
                    ValidationUtil.sanitizeCsvField(eventId),
                    ValidationUtil.sanitizeCsvField(eventTitle),
                    ValidationUtil.sanitizeCsvField(a.get("userName")),
                    ValidationUtil.sanitizeCsvField(a.get("userEmail")),
                    ValidationUtil.sanitizeCsvField(a.get("rollNo")),
                    ValidationUtil.sanitizeCsvField(a.get("bookedAt")),
                    ValidationUtil.sanitizeCsvField(att)
                );
                bw.write(row);
                bw.newLine();
            }
        }
        return out;
    }

    /** Exports a club's approved member roster to a formula-safe CSV file. */
    public static Path exportClubRosterCsv(int clubId, String clubName, List<Map<String, Object>> members)
            throws IOException {
        Files.createDirectories(exportDir);
        String stamp = LocalDateTime.now().format(FILE_TS);
        String fileName = ValidationUtil.sanitizeFileName("club_" + clubId + "_roster_" + stamp + ".csv");
        Path out = exportDir.resolve(fileName);

        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("UserID,ClubID,ClubName,StudentName,Email,RollNo,Status,JoinedAt");
            bw.newLine();
            for (Map<String, Object> m : members) {
                String row = String.join(",",
                    ValidationUtil.sanitizeCsvField(m.get("userId")),
                    ValidationUtil.sanitizeCsvField(clubId),
                    ValidationUtil.sanitizeCsvField(clubName),
                    ValidationUtil.sanitizeCsvField(m.get("userName")),
                    ValidationUtil.sanitizeCsvField(m.get("userEmail")),
                    ValidationUtil.sanitizeCsvField(m.get("rollNo")),
                    ValidationUtil.sanitizeCsvField(m.get("status")),
                    ValidationUtil.sanitizeCsvField(m.get("requestedAt"))
                );
                bw.write(row);
                bw.newLine();
            }
        }
        return out;
    }

    /** Exports a student's campus activity & attendance transcript to a clean .txt file. */
    public static Path exportStudentActivitySummary(
            SessionContext session,
            List<Map<String, Object>> memberships,
            List<Map<String, Object>> bookings,
            int feedbackCount) throws IOException {
        Files.createDirectories(exportDir);
        String fileName = ValidationUtil.sanitizeFileName("activity_summary_" + session.getRollNo() + ".txt");
        Path out = exportDir.resolve(fileName);

        long approvedClubs = memberships.stream()
            .filter(m -> "APPROVED".equalsIgnoreCase(String.valueOf(m.get("status"))))
            .count();
        long presentCount = bookings.stream()
            .filter(b -> "PRESENT".equalsIgnoreCase(String.valueOf(b.get("attendanceStatus"))))
            .count();

        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("====================================================================");
            bw.newLine();
            bw.write("         NEXUS CAMPUS — STUDENT CO-CURRICULAR ACTIVITY SUMMARY");
            bw.newLine();
            bw.write("====================================================================");
            bw.newLine();
            bw.write("Student Name     : " + session.getName());
            bw.newLine();
            bw.write("Roll Number      : " + session.getRollNo());
            bw.newLine();
            bw.write("Email            : " + session.getEmail());
            bw.newLine();
            bw.write("Generated On     : " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            bw.newLine();
            bw.write("--------------------------------------------------------------------");
            bw.newLine();
            bw.write("Approved Clubs   : " + approvedClubs);
            bw.newLine();
            bw.write("Events Booked    : " + bookings.size());
            bw.newLine();
            bw.write("Events Attended  : " + presentCount);
            bw.newLine();
            bw.write("Reviews Posted   : " + feedbackCount);
            bw.newLine();
            bw.write("--------------------------------------------------------------------");
            bw.newLine();
            bw.write("CLUB MEMBERSHIPS:");
            bw.newLine();
            if (memberships.isEmpty()) {
                bw.write("  (None)");
                bw.newLine();
            } else {
                for (Map<String, Object> m : memberships) {
                    bw.write("  - " + m.get("clubName") + " [" + m.get("clubSource") + "] -> " + m.get("status"));
                    bw.newLine();
                }
            }
            bw.newLine();
            bw.write("EVENT BOOKINGS & ATTENDANCE:");
            bw.newLine();
            if (bookings.isEmpty()) {
                bw.write("  (None)");
                bw.newLine();
            } else {
                for (Map<String, Object> b : bookings) {
                    String att = b.get("attendanceStatus") != null ? String.valueOf(b.get("attendanceStatus")) : "UNMARKED";
                    bw.write("  - #" + b.get("id") + " " + b.get("eventTitle") + " (" + b.get("eventDate") + ") -> " + att);
                    bw.newLine();
                }
            }
            bw.write("====================================================================");
            bw.newLine();
        }
        return out;
    }
}
