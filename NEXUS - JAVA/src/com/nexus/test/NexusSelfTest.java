package com.nexus.test;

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
import com.nexus.util.FilePersistenceUtil;
import com.nexus.util.PasswordUtil;
import com.nexus.util.ValidationUtil;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * NexusSelfTest — Pure JDK automated unit & concurrency verification suite.
 * Covers Validation, Cryptography, RBAC & Lockout Security, Stream Reporting,
 * File Persistence, and Multi-threaded Audit Logging.
 */
public class NexusSelfTest {

    private static int passed = 0;
    private static int failed = 0;

    @FunctionalInterface
    private interface TestCase {
        void run() throws Exception;
    }

    private static void test(String name, TestCase tc) {
        try {
            tc.run();
            passed++;
            System.out.println("  [PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("  [FAIL] " + name + " -> " + t.getMessage());
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertThrows(Class<? extends Throwable> exClass, TestCase action, String msg) {
        try {
            action.run();
        } catch (Throwable t) {
            if (exClass.isInstance(t)) return;
            throw new AssertionError(msg + " (unexpected exception: " + t.getClass().getSimpleName() + ")");
        }
        throw new AssertionError(msg + " (expected " + exClass.getSimpleName() + " to be thrown)");
    }

    public static void main(String[] args) throws Exception {
        System.out.println("============================================================================");
        System.out.println("          NEXUS CAMPUS — Automated Verification & Self-Test Suite           ");
        System.out.println("============================================================================");

        // 1. Input Validation Tests
        System.out.println("\n[1] Input Validation & Sanitization Tests");
        test("Email validation normalizes valid @chitkara.edu.in address", () ->
            assertEquals("lakshita@chitkara.edu.in",
                ValidationUtil.validateChitkaraEmail("  Lakshita@Chitkara.Edu.In "), "email"));

        test("Email validation rejects external domain and spaces", () -> {
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validateChitkaraEmail("user@gmail.com"), "external domain");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validateChitkaraEmail("bad user@chitkara.edu.in"), "spaces");
        });

        test("Roll number validation accepts 10 digits and rejects malformed input", () -> {
            assertEquals("2310990001", ValidationUtil.validateRollNo("2310990001"), "valid roll");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validateRollNo("231099"), "short roll");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validateRollNo("231099000A"), "non-digit roll");
        });

        test("Password strength policy enforces length, case, digit, special char", () -> {
            assertEquals("Campus@2026", ValidationUtil.validatePasswordStrength("Campus@2026"), "strong");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validatePasswordStrength("weak"), "too short");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validatePasswordStrength("alllowercase1@"), "missing uppercase");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validatePasswordStrength("NoSpecial123"), "missing special");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validatePasswordStrength("Bad Pass@1"), "contains space");
        });

        test("Strict calendar date validation rejects Feb 30 and past dates", () -> {
            String future = LocalDate.now().plusDays(10).toString();
            assertEquals(LocalDate.now().plusDays(10), ValidationUtil.validateIsoDate(future, false), "future date");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validateIsoDate("2026-02-30", true), "invalid calendar date");
            assertThrows(ValidationException.class,
                () -> ValidationUtil.validateIsoDate("2020-01-01", false), "past date");
        });

        test("CSV formula injection and filename traversal sanitization", () -> {
            assertEquals("\"'=CMD|'/C calc'!A0\"", ValidationUtil.sanitizeCsvField("=CMD|'/C calc'!A0"), "csv formula");
            assertEquals("\"\"\"quoted\"\"\"", ValidationUtil.sanitizeCsvField("\"quoted\""), "csv quotes");
            assertTrue(!ValidationUtil.sanitizeFileName("../../etc/passwd").contains("/"), "no slash in filename");
        });

        // 2. Cryptography Tests
        System.out.println("\n[2] Password Hashing (PBKDF2WithHmacSHA256) Tests");
        test("Salted PBKDF2 hashing produces unique hashes and verifies correctly", () -> {
            String h1 = PasswordUtil.hash("Campus@2026");
            String h2 = PasswordUtil.hash("Campus@2026");
            assertTrue(!h1.equals(h2), "Random 16-byte salt must produce unique hashes");
            assertTrue(PasswordUtil.isValidFormat(h1), "Hashed output must match PBKDF2 format");
            assertTrue(!PasswordUtil.isValidFormat("Student@123"), "Plaintext seed password must fail format check");
            assertTrue(PasswordUtil.verify("Campus@2026", h1), "Valid password must verify");
            assertTrue(!PasswordUtil.verify("Wrong@2026", h1), "Wrong password must fail");
            assertTrue(!PasswordUtil.verify(null, h1), "Null password must safely return false");
        });

        // 3. Security, RBAC & Brute-Force Lockout Tests
        System.out.println("\n[3] Security, RBAC & Account Lockout Tests");
        Path tempDir = Files.createTempDirectory("nexus_test_");
        Path tempLog = tempDir.resolve("test_audit.log");
        Path tempExports = tempDir.resolve("exports");
        AuditLogger.setLogPath(tempLog);
        FilePersistenceUtil.setExportDir(tempExports);

        test("RBAC requireRole allows matching role and blocks unauthorized role", () -> {
            SessionContext student = new SessionContext(10, "Lakshita", "lakshita@chitkara.edu.in", "2310990001", Role.STUDENT);
            SecurityService.requireRole(student, Role.STUDENT);
            assertThrows(AuthorizationException.class,
                () -> SecurityService.requireRole(student, Role.ADMIN), "student accessing admin");
            assertThrows(AuthorizationException.class,
                () -> SecurityService.requireRole(null, Role.STUDENT), "null session");
        });

        test("Admin self-demotion guard blocks demoting own active ADMIN account", () -> {
            SessionContext admin = new SessionContext(1, "Admin", "admin@chitkara.edu.in", "1000000001", Role.ADMIN);
            assertThrows(AuthorizationException.class,
                () -> SecurityService.preventSelfDemotion(admin, 1, "STUDENT"), "self demotion");
            SecurityService.preventSelfDemotion(admin, 2, "STUDENT"); // different user allowed
        });

        test("Login brute-force protection locks account after 5 failures and resets on success", () -> {
            SecurityService.resetAllLoginAttempts();
            String email = "victim@chitkara.edu.in";
            for (int i = 1; i <= 4; i++) {
                assertEquals(i, SecurityService.recordLoginFailure(email), "failure count");
                SecurityService.checkLoginAllowed(email);
            }
            assertEquals(5, SecurityService.recordLoginFailure(email), "5th failure triggers lockout");
            assertThrows(AuthorizationException.class,
                () -> SecurityService.checkLoginAllowed(email), "locked account must block login");

            SessionContext recovered = new SessionContext(5, "User", email, "2310990099", Role.STUDENT);
            SecurityService.recordLoginSuccess(recovered);
            SecurityService.checkLoginAllowed(email);
        });

        test("Admin unlockAccount clears active brute-force lockout and Coordinator is blocked from Admin", () -> {
            SecurityService.resetAllLoginAttempts();
            String lockedEmail = "locked@chitkara.edu.in";
            for (int i = 0; i < SecurityService.MAX_FAILED_ATTEMPTS; i++) {
                SecurityService.recordLoginFailure(lockedEmail);
            }
            assertTrue(SecurityService.isLockedOut(lockedEmail), "Account should be locked");
            assertTrue(SecurityService.unlockAccount(lockedEmail), "Admin unlock should clear lockout");
            assertTrue(!SecurityService.isLockedOut(lockedEmail), "Account should no longer be locked");
            SecurityService.checkLoginAllowed(lockedEmail);

            SessionContext coord = new SessionContext(2, "Head", "head@chitkara.edu.in", "2210990001", Role.COORDINATOR);
            assertThrows(AuthorizationException.class,
                () -> SecurityService.requireRole(coord, Role.ADMIN), "coordinator accessing admin");
        });

        // 4. Stream API Reporting & Collection Logic Tests
        System.out.println("\n[4] Stream API Reporting & Collection Aggregation Tests");
        test("Stream filterAndSortEvents filters by keyword, seat availability, and popularity", () -> {
            List<EventSummary> sample = List.of(
                new EventSummary(1, "HackCampus 24h", "Code2Chill", "Technical", "2026-12-10", "10:00 AM", "Turing Lab", 100, 100, "OPEN"),
                new EventSummary(2, "AI Bootcamp", "Nexera A.I", "Technical", "2026-12-12", "02:00 PM", "Einstein Hall", 100, 80, "OPEN"),
                new EventSummary(3, "Vocal Jam", "Dhwani", "Cultural", "2026-12-11", "04:00 PM", "Rhapsody Hall", 80, 20, "OPEN")
            );
            List<EventSummary> openTech = StreamReportService.filterAndSortEvents(sample, "technical", true, true);
            assertEquals(1, openTech.size(), "only 1 technical event has seats left");
            assertEquals(2, openTech.get(0).getId(), "AI Bootcamp should remain");

            List<EventSummary> hot = StreamReportService.findHighDemandEvents(sample, 75.0);
            assertEquals(2, hot.size(), "two events >= 75% occupancy");
            assertEquals(100.0, hot.get(0).getOccupancyPercent(), "sorted by occupancy desc");
            assertEquals(68.33, Math.round(StreamReportService.averageCappedOccupancy(sample) * 100.0) / 100.0, "avg occupancy");
        });

        test("Stream aggregateClubsByCategory groups clubs and sums members/events", () -> {
            List<ClubSummary> clubs = List.of(
                new ClubSummary(1, "Code2Chill", "Technical", "OSL", "Lead1", 40, 3),
                new ClubSummary(2, "ALGOSORT", "Technical", "OSA", "Lead2", 25, 2),
                new ClubSummary(3, "Dhwani", "Music", "OSA", "Lead3", 30, 4)
            );
            List<CategoryMetrics> metrics = StreamReportService.aggregateClubsByCategory(clubs);
            assertEquals(2, metrics.size(), "2 distinct categories");
            assertEquals("Technical", metrics.get(0).category, "sorted by totalMembers desc");
            assertEquals(65, metrics.get(0).totalMembers, "40 + 25 members");
            assertEquals(5, metrics.get(0).totalEvents, "3 + 2 events");
        });

        // 5. Concurrency & File Persistence Tests
        System.out.println("\n[5] Concurrency & File Persistence Tests");
        test("Concurrent AuditLogger safely writes 200 lines across 10 threads without corruption", () -> {
            Files.deleteIfExists(tempLog);
            int threads = 10;
            int perThread = 20;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(threads);

            for (int t = 0; t < threads; t++) {
                final int tid = t;
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        for (int j = 0; j < perThread; j++) {
                            AuditLogger.log("INFO", "thread" + tid + "@chitkara.edu.in",
                                "CONCURRENT_TEST", "seq=" + j);
                        }
                    } catch (InterruptedException ignored) {
                    } finally {
                        done.countDown();
                    }
                });
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(done.await(15, TimeUnit.SECONDS), "All threads should finish");
            pool.shutdown();

            List<String> allLines = AuditLogger.readRecent("", 500);
            assertEquals(threads * perThread, allLines.size(), "Exact 200 non-interleaved audit lines");
            List<String> filtered = AuditLogger.readRecent("thread3@", 100);
            assertEquals(perThread, filtered.size(), "Stream filter matches thread3 entries");
        });

        test("FilePersistenceUtil exports ticket pass and sanitized CSV attendees file", () -> {
            SessionContext stu = new SessionContext(11, "Rohit", "rohit@chitkara.edu.in", "2310990002", Role.STUDENT);
            Map<String, Object> booking = new LinkedHashMap<>();
            booking.put("id", 42);
            booking.put("eventTitle", "HackCampus");
            booking.put("clubName", "Code2Chill");
            booking.put("eventDate", "2026-12-20");
            booking.put("eventTime", "10:00 AM");
            booking.put("venue", "Turing Lab");
            booking.put("attendanceStatus", "PRESENT");
            booking.put("bookedAt", "2026-12-07 15:00:00");

            Path passFile = FilePersistenceUtil.exportStudentTicketPass(stu, booking);
            String passContent = Files.readString(passFile);
            assertTrue(passContent.contains("Ticket ID   : #42"), "Pass contains ticket ID");
            assertTrue(passContent.contains("Rohit (2310990002)"), "Pass contains holder");

            Map<String, Object> attRow = new LinkedHashMap<>();
            attRow.put("id", 42);
            attRow.put("userName", "=EVIL_FORMULA()");
            attRow.put("userEmail", "rohit@chitkara.edu.in");
            attRow.put("rollNo", "2310990002");
            attRow.put("bookedAt", "2026-12-07");
            attRow.put("attendanceStatus", "PRESENT");

            Path csvFile = FilePersistenceUtil.exportAttendeesCsv(7, "HackCampus", List.of(attRow));
            String csvContent = Files.readString(csvFile);
            assertTrue(csvContent.contains("\"'=EVIL_FORMULA()\""), "CSV formula injection must be neutralized");

            Path rosterCsv = FilePersistenceUtil.exportClubRosterCsv(3, "C2S2 DHWANI CLUB", List.of(Map.of(
                "userId", 11, "userName", "Rohit", "userEmail", "rohit@chitkara.edu.in",
                "rollNo", "2310990002", "status", "APPROVED", "requestedAt", "2026-12-07"
            )));
            assertTrue(Files.readString(rosterCsv).contains("C2S2 DHWANI CLUB"), "Roster CSV contains club name");

            Path summaryTxt = FilePersistenceUtil.exportStudentActivitySummary(
                stu,
                List.of(Map.of("clubName", "Code2Chill", "clubSource", "OSL", "status", "APPROVED")),
                List.of(booking),
                2);
            String summaryContent = Files.readString(summaryTxt);
            assertTrue(summaryContent.contains("Approved Clubs   : 1"), "Activity summary counts approved clubs");
            assertTrue(summaryContent.contains("Reviews Posted   : 2"), "Activity summary tracks feedback count");
        });

        System.out.println("\n============================================================================");
        System.out.println("  TEST SUMMARY: " + passed + " PASSED, " + failed + " FAILED (Total: " + (passed + failed) + ")");
        System.out.println("============================================================================");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
