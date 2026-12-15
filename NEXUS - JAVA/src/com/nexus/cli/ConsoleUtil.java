package com.nexus.cli;

import com.nexus.exception.ValidationException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;

/**
 * ConsoleUtil — Command Line Presentation Helper for NEXUS CAMPUS.
 * Provides ANSI colored banners, shared ASCII table formatting, and validated console input.
 */
public class ConsoleUtil {

    private static final BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));

    @FunctionalInterface
    public interface InputValidator<T> {
        T validate(String raw) throws ValidationException;
    }

    // ANSI Colors (supported on Windows 10/11 Terminal, PowerShell, CMD)
    public static final String RESET   = "\u001B[0m";
    public static final String BOLD    = "\u001B[1m";
    public static final String RED     = "\u001B[31m";
    public static final String GREEN   = "\u001B[32m";
    public static final String YELLOW  = "\u001B[33m";
    public static final String BLUE    = "\u001B[34m";
    public static final String PURPLE  = "\u001B[35m";
    public static final String CYAN    = "\u001B[36m";
    public static final String WHITE   = "\u001B[37m";

    public static void banner() {
        System.out.println(CYAN + BOLD);
        System.out.println("============================================================================");
        System.out.println("                                NEXUS CAMPUS                                ");
        System.out.println("============================================================================" + RESET);
        System.out.println();
    }

    public static void section(String title) {
        System.out.println();
        System.out.println(PURPLE + BOLD + ">>> " + title.toUpperCase() + " <<<" + RESET);
        System.out.println(PURPLE + "----------------------------------------------------------------------------" + RESET);
    }

    public static void success(String msg) {
        System.out.println(GREEN + BOLD + "[SUCCESS] " + RESET + GREEN + msg + RESET);
    }

    public static void error(String msg) {
        System.out.println(RED + BOLD + "[ERROR] " + RESET + RED + msg + RESET);
    }

    public static void info(String msg) {
        System.out.println(CYAN + "[INFO] " + RESET + msg);
    }

    public static void warn(String msg) {
        System.out.println(YELLOW + "[WARNING] " + RESET + msg);
    }

    public static String readString(String prompt) {
        System.out.print(BOLD + prompt + ": " + RESET);
        try {
            String line = reader.readLine();
            return (line == null) ? "" : line.trim();
        } catch (Exception e) {
            return "";
        }
    }

    public static String readOptionalString(String prompt, String currentDefault) {
        String val = readString(prompt + " [Enter to keep '" + currentDefault + "']");
        return val.isEmpty() ? currentDefault : val;
    }

    public static String readRequiredString(String prompt) {
        while (true) {
            String val = readString(prompt);
            if (!val.isEmpty()) return val;
            error("Value cannot be blank. Please try again.");
        }
    }

    /**
     * Reads a password via the shared BufferedReader so input works reliably in all terminals and IDEs.
     */
    public static String readPassword(String prompt) {
        return readRequiredString(prompt);
    }

    /** Loops until user input passes the supplied ValidationUtil rule. */
    public static <T> T readValidated(String prompt, InputValidator<T> validator) {
        while (true) {
            String raw = readRequiredString(prompt);
            try {
                return validator.validate(raw);
            } catch (ValidationException e) {
                error(e.getMessage());
            }
        }
    }

    public static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(BOLD + prompt + " (" + min + "-" + max + "): " + RESET);
            try {
                String line = reader.readLine();
                if (line == null) return min;
                int val = Integer.parseInt(line.trim());
                if (val >= min && val <= max) return val;
                error("Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                error("Invalid input. Please enter a valid number.");
            } catch (Exception e) {
                return min;
            }
        }
    }

    public static boolean confirm(String prompt) {
        System.out.print(YELLOW + BOLD + prompt + " (y/N): " + RESET);
        try {
            String line = reader.readLine();
            return line != null && line.trim().equalsIgnoreCase("y");
        } catch (Exception e) {
            return false;
        }
    }

    public static void pause() {
        System.out.print(CYAN + "\nPress ENTER to continue..." + RESET);
        try {
            reader.readLine();
        } catch (Exception ignored) {}
    }

    /** Shared table renderer for clubs (always displays Head of Club when available). */
    public static void printClubsTable(List<Map<String, Object>> clubs, boolean includeCoordinatorEmail) {
        List<String> headers = includeCoordinatorEmail
            ? List.of("ID", "Club Name", "Body", "Category", "Head of Club", "Head Email", "Members")
            : List.of("ID", "Club Name", "Body", "Category", "Head of Club", "Members");
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> c : clubs) {
            String headDisplay = c.get("headName") != null && !String.valueOf(c.get("headName")).isBlank()
                ? String.valueOf(c.get("headName"))
                : (c.get("coordinatorName") != null ? String.valueOf(c.get("coordinatorName")) : "Unassigned");
            if (includeCoordinatorEmail) {
                String headEmail = c.get("coordinatorEmail") != null ? String.valueOf(c.get("coordinatorEmail")) : "-";
                rows.add(List.of(
                    String.valueOf(c.get("id")),
                    String.valueOf(c.get("name")),
                    String.valueOf(c.get("source")),
                    String.valueOf(c.get("category")),
                    headDisplay,
                    headEmail,
                    String.valueOf(c.get("memberCount"))
                ));
            } else {
                rows.add(List.of(
                    String.valueOf(c.get("id")),
                    String.valueOf(c.get("name")),
                    String.valueOf(c.get("source")),
                    String.valueOf(c.get("category")),
                    headDisplay,
                    String.valueOf(c.get("memberCount"))
                ));
            }
        }
        printTable(headers, rows);
    }

    /** Prints detailed Club Profile including Head of Club Name & Info. */
    public static void printClubDetails(Map<String, Object> c) {
        section("Club Details: " + c.get("name"));
        System.out.println("ID           : " + c.get("id"));
        System.out.println("Governing    : " + c.get("source") + " (Office of Student Affairs / Life)");
        System.out.println("Category     : " + c.get("category"));
        String headName = c.get("headName") != null && !String.valueOf(c.get("headName")).isBlank()
            ? String.valueOf(c.get("headName"))
            : (c.get("coordinatorName") != null ? String.valueOf(c.get("coordinatorName")) : "Not Assigned");
        String headInfo = c.get("headInfo") != null && !String.valueOf(c.get("headInfo")).isBlank()
            ? String.valueOf(c.get("headInfo"))
            : "No additional head info provided.";
        String headEmail = c.get("coordinatorEmail") != null ? String.valueOf(c.get("coordinatorEmail")) : "-";
        System.out.println("Head of Club : " + BOLD + headName + RESET + " (Login: " + headEmail + ")");
        System.out.println("Head Info    : " + headInfo);
        System.out.println("Members      : " + c.get("memberCount") + " approved student members");
        System.out.println("Pending Req. : " + c.getOrDefault("pendingCount", 0));
        System.out.println("Total Events : " + c.get("eventCount") + " events organized");
        System.out.println("Description  : " + c.get("description"));
    }

    /** Shared renderer for Campus & Club Announcements. */
    public static void printAnnouncements(List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) {
            info("No announcements posted yet.");
            return;
        }
        for (Map<String, Object> a : list) {
            System.out.println(BOLD + "  [" + a.get("scopeName") + "] " + a.get("title") + RESET
                + " (by " + a.get("authorName") + " [" + a.get("authorRole") + "] on " + a.get("createdAt") + ")");
            System.out.println("    " + a.get("message"));
            System.out.println();
        }
    }

    /** Shared table renderer for events (eliminates duplication across portals). */
    public static void printEventsTable(List<Map<String, Object>> events, boolean showAvailableSeats) {
        List<String> headers = showAvailableSeats
            ? List.of("ID", "Event Title", "Club", "Date", "Time", "Venue", "Seats Available")
            : List.of("ID", "Event Title", "Club", "Date", "Status", "Booked / Cap");
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> ev : events) {
            String club = ev.get("clubName") != null ? String.valueOf(ev.get("clubName")) : "Campus-Wide";
            if (showAvailableSeats) {
                int cap = ((Number) ev.get("capacity")).intValue();
                int booked = ((Number) ev.get("bookedCount")).intValue();
                String seats = (cap == 0) ? "Unlimited" : Math.max(0, cap - booked) + "/" + cap;
                rows.add(List.of(
                    String.valueOf(ev.get("id")),
                    String.valueOf(ev.get("title")),
                    club,
                    String.valueOf(ev.get("eventDate")),
                    String.valueOf(ev.get("eventTime")),
                    String.valueOf(ev.get("venue")),
                    seats
                ));
            } else {
                rows.add(List.of(
                    String.valueOf(ev.get("id")),
                    String.valueOf(ev.get("title")),
                    club,
                    String.valueOf(ev.get("eventDate")),
                    "[" + ev.get("status") + "]",
                    ev.get("bookedCount") + " / " + ev.get("capacity")
                ));
            }
        }
        printTable(headers, rows);
    }

    /** Shared table renderer for event attendance turnout analytics. */
    public static void printAttendanceSummaryTable(List<Map<String, Object>> summary) {
        List<String> headers = List.of("Event ID", "Title", "Club", "Date", "Booked", "Present", "Absent", "Attendance %");
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> s : summary) {
            int total = ((Number) s.get("totalBookings")).intValue();
            int present = (s.get("presentCount") != null) ? ((Number) s.get("presentCount")).intValue() : 0;
            int absent = (s.get("absentCount") != null) ? ((Number) s.get("absentCount")).intValue() : 0;
            double rate = (total > 0) ? ((double) present / total * 100.0) : 0.0;
            rows.add(List.of(
                String.valueOf(s.get("eventId")),
                String.valueOf(s.get("eventTitle")),
                String.valueOf(s.get("clubName") != null ? s.get("clubName") : "Campus-Wide"),
                String.valueOf(s.get("eventDate")),
                String.valueOf(total),
                String.valueOf(present),
                String.valueOf(absent),
                String.format("%.1f%%", rate)
            ));
        }
        printTable(headers, rows);
    }

    /**
     * Prints a beautiful ASCII table with auto-fitted columns.
     */
    public static void printTable(List<String> headers, List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) {
            info("(No records found)");
            return;
        }

        int cols = headers.size();
        int[] widths = new int[cols];

        for (int i = 0; i < cols; i++) {
            widths[i] = headers.get(i).length();
        }

        for (List<String> row : rows) {
            for (int i = 0; i < cols && i < row.size(); i++) {
                String cell = (row.get(i) == null) ? "-" : row.get(i);
                if (cell.length() > widths[i]) {
                    widths[i] = Math.min(cell.length(), 60); // Max width cap
                }
            }
        }

        StringBuilder border = new StringBuilder("+");
        for (int w : widths) {
            border.append("-".repeat(w + 2)).append("+");
        }
        System.out.println(border);

        StringBuilder headerLine = new StringBuilder("|");
        for (int i = 0; i < cols; i++) {
            headerLine.append(" ").append(pad(headers.get(i), widths[i])).append(" |");
        }
        System.out.println(BOLD + headerLine + RESET);
        System.out.println(border);

        for (List<String> row : rows) {
            StringBuilder rowLine = new StringBuilder("|");
            for (int i = 0; i < cols; i++) {
                String val = (i < row.size() && row.get(i) != null) ? row.get(i) : "-";
                if (val.length() > widths[i]) {
                    val = val.substring(0, widths[i] - 3) + "...";
                }
                rowLine.append(" ").append(pad(val, widths[i])).append(" |");
            }
            System.out.println(rowLine);
        }

        System.out.println(border);
    }

    private static String pad(String s, int length) {
        if (s == null) s = "-";
        if (s.length() >= length) return s;
        return s + " ".repeat(length - s.length());
    }
}
