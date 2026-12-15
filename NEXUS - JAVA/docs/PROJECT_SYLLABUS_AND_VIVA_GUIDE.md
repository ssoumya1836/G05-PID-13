# NEXUS CAMPUS — Unit VI Guided Java Project & Viva Documentation

> **Project**: NEXUS CAMPUS (Chitkara University Club, Event & Attendance Management System)  
> **Tech Stack**: Core Java (JDK 17) • Pure JDBC (`java.sql.*`) • MySQL 8.0 • Java NIO File Persistence • Stream API • `ExecutorService` Concurrency  
> **UI Constraint**: Interactive Console/CLI preserved as-is (ANSI-colored banners & auto-fitting ASCII tables; zero web/GUI frameworks)

---

## 1. Unit VI Syllabus Coverage Matrix

| Syllabus Topic | Implementation in NEXUS CAMPUS | Key Files |
|---|---|---|
| **Problem Definition & Use Cases** | 4-actor campus club & event lifecycle (Public, Student, Coordinator, Admin) | `NexusCampusApp.java`, `cli/*` |
| **Class / Package Structure** | 8 cohesive packages separating UI, services, security, DAOs, models, exceptions, utilities, and tests | `com.nexus.*` |
| **Data Model** | Typed POJOs & Enums (`Role`, `SessionContext`, `ClubSummary`, `EventSummary`) + 6-table MySQL relational schema | `model/*`, `database/schema.sql` |
| **Collection-Based Logic** | `List`, `Map`, `LinkedHashMap`, `Set`, `ConcurrentHashMap`, `Comparator` | `StreamReportService.java`, `SecurityService.java`, `ValidationUtil.java` |
| **File & JDBC Persistence** | Pure JDBC (`DBUtil`, 7 DAOs) + NIO File I/O (`AuditLogger`, `FilePersistenceUtil`, concurrent report export) | `dao/*`, `util/DBUtil.java`, `util/AuditLogger.java`, `util/FilePersistenceUtil.java` |
| **Stream-Based Reporting** | `stream()`, `filter()`, `map()`, `sorted()`, `Collectors.groupingBy()`, `mapToDouble().average()` | `service/StreamReportService.java`, `StudentCLI.java`, `AdminCLI.java` |
| **Concurrency** | `ExecutorService` (3-thread report generation), `synchronized` file audit logger, `ConcurrentHashMap` lockout, MySQL `SELECT ... FOR UPDATE` | `StreamReportService.java`, `AuditLogger.java`, `SecurityService.java`, `BookingDAO.java` |
| **Input Validation & Exceptions** | Centralized `ValidationUtil` + custom `NexusException`, `ValidationException`, `AuthorizationException` | `util/ValidationUtil.java`, `exception/*` |
| **Security & Auth Checks** | PBKDF2 hashing, strong password policy, 5-attempt lockout, RBAC `SessionContext`, ownership guards, admin re-auth, CSV formula sanitization | `security/SecurityService.java`, `util/PasswordUtil.java` |
| **Testing, Debugging & Refactoring** | Shared table renderers in `ConsoleUtil`, SQL/env bug fixes, 14 automated unit & concurrency tests | `test/NexusSelfTest.java`, `cli/ConsoleUtil.java` |

---

## 2. Step-by-Step Implementation & Enhancement Log

Below is the exact sequence of changes implemented on top of the initial codebase while preserving the existing CLI look and feel.

### Step 1: Typed Data Models, Custom Exceptions & Centralized Validation
1. **Created `com.nexus.model` package**:
   - `Role.java`: Enum (`STUDENT`, `COORDINATOR`, `ADMIN`) with safe `fromString()` parsing.
   - `SessionContext.java`: Immutable authenticated session object storing `sessionId`, `userId`, `name`, `email`, `rollNo`, `role`, and `loginTime`.
   - `ClubSummary.java` and `EventSummary.java`: Typed POJOs mapped from DAO query results, encapsulating occupancy calculations (`getRemainingSeats()`, `getOccupancyPercent()`, `hasAvailableSeats()`).
2. **Created `com.nexus.exception` package**:
   - `NexusException.java`: Base checked application exception.
   - `ValidationException.java`: Thrown when user input violates format, calendar, or policy rules.
   - `AuthorizationException.java`: Thrown when RBAC, resource ownership, or login-lockout security checks fail.
3. **Created `src/com/nexus/util/ValidationUtil.java`**:
   - Consolidated scattered inline checks into reusable validators:
     - `validateText()` — trims, enforces min/max length, strips control characters.
     - `validateChitkaraEmail()` — normalizes lowercase and verifies `@chitkara.edu.in` format.
     - `validateRollNo()` — enforces exact 10-digit university roll number (`\d{10}`).
     - `validatePasswordStrength()` — requires 8–72 chars, uppercase, lowercase, digit, special character, and no whitespace.
     - `validateIsoDate()` — uses `DateTimeFormatter` with `ResolverStyle.STRICT` (`uuuu-MM-dd`) so invalid dates like `2026-02-30` or past dates (when disallowed) are rejected cleanly before hitting JDBC.
     - `validateClubSource()` & `validateEventStatus()` — `Set`-backed allowlists (`OSA`/`OSL`/`OTHER`, `OPEN`/`DONE`/`CANCELLED`).
     - `sanitizeCsvField()` — neutralizes spreadsheet formula injection (`=`, `+`, `-`, `@`, tab) when exporting CSVs.
     - `sanitizeFileName()` — strips path traversal characters (`../`, slashes).

### Step 2: File Persistence, Thread-Safe Audit Logging & Security Service
1. **Created `src/com/nexus/util/AuditLogger.java`**:
   - Thread-safe append-only security and activity logger writing to `logs/nexus_audit.log` using `synchronized (FILE_LOCK)` and `BufferedWriter` (`UTF-8`).
   - Provides `readRecent(filterKeyword, limit)` using `BufferedReader.lines()` + Java `Stream.filter()` so admins can inspect and search audit trails.
2. **Created `src/com/nexus/util/FilePersistenceUtil.java`**:
   - `exportStudentTicketPass()`: Exports a formatted `.txt` event ticket pass into `exports/pass_ticket_<id>.txt`.
   - `exportAttendeesCsv()`: Exports event attendees into `exports/event_<id>_attendees_<timestamp>.csv` with `ValidationUtil.sanitizeCsvField()` applied to every cell.
3. **Created `src/com/nexus/security/SecurityService.java`**:
   - **Brute-Force Login Lockout**: Uses `ConcurrentHashMap<String, AttemptRecord>` with per-record synchronization; locks an email for 60 seconds after 5 consecutive failed login attempts and clears on successful login.
   - **RBAC Enforcement**: `requireRole(SessionContext, Role)` validates session presence and role before entering any portal.
   - **Ownership Checks (IDOR Prevention)**:
     - `requireClubCoordinator(session, clubId)` — ensures a coordinator can only view rosters or create events for clubs they actually coordinate.
     - `requireEventCoordinator(session, eventId)` — ensures a coordinator can only view attendees, export CSVs, edit, close, or cancel events belonging to their own clubs.
     - `requireBookingCoordinator(session, bookingId)` — ensures a coordinator can only mark attendance for bookings of their own club's events.
     - `requireBookingOwner(session, bookingId)` — ensures a student can only cancel or export their own ticket passes.
     - `requirePendingMembershipOwner(session, requestId)` — ensures a student can only withdraw their own `PENDING` club requests.
   - **Privilege & Re-Authentication Guards**:
     - `preventSelfDemotion()` stops an Admin from demoting their own active `ADMIN` account.
     - `verifyCurrentUserPassword()` re-verifies the logged-in user's password against MySQL PBKDF2 hashes before sensitive operations.

### Step 3: Stream-Based Reporting, Concurrency & DAO/Bug Fixes
1. **Created `src/com/nexus/service/StreamReportService.java`**:
   - `toEventSummaries()` / `toClubSummaries()` — converts DAO maps via `.stream().map(...)`.
   - `filterAndSortEvents()` — in-memory Stream filtering (keyword across title/club/category/venue + available-seats toggle) and `Comparator` sorting (date vs. popularity).
   - `aggregateClubsByCategory()` — uses `Collectors.groupingBy(ClubSummary::getCategory, LinkedHashMap::new, Collectors.toList())` and `mapToInt().sum()` to summarize club count, members, and events per category.
   - `findHighDemandEvents()` & `averageCappedOccupancy()` — filters capacity-capped events at `>= 75%` occupancy and calculates campus-wide average occupancy using `mapToDouble().average()`.
   - `exportExecutiveReportConcurrently()` — uses `Executors.newFixedThreadPool(3)` (`Future<...>`) to fetch dashboard KPIs, top clubs, and top events concurrently, then writes a consolidated report file to `exports/`.
2. **Fixed Bugs & Security Issues in Existing Data Layer**:
   - **`DBUtil.java` (Line 74)**: Fixed `System.getenv("root")` -> `System.getenv("DB_PASSWORD")` so environment-based DB passwords actually work as documented.
   - **`AttendanceDAO.java` (`summaryByEvent`)**: Replaced raw SQL string concatenation (`"WHERE e.club_id=" + clubId`) with a parameterized `PreparedStatement` query (`WHERE e.club_id=?`).
   - **`UserDAO.java`**: Added `updatePassword(userId, newPasswordHash)` and `existsByRollNo(rollNo)`.
   - **`MembershipDAO.java`**: Added `withdrawPending(requestId, userId)`.
   - **`NexusCampusApp.java`**: Updated `initializeDatabaseData()` to provision the documented demo accounts (`admin@chitkara.edu.in`, `dhwani.lead@chitkara.edu.in`, `chill.lead@chitkara.edu.in`, `lakshita@chitkara.edu.in`, `rohit@chitkara.edu.in`) with valid `PBKDF2WithHmacSHA256` hashes and coordinator assignments if missing.

### Step 4: Code Review, Duplication Removal & CLI Portal Enhancements (UI Preserved)
1. **`ConsoleUtil.java` (Refactoring & Duplication Removal)**:
   - Extracted shared `printClubsTable()`, `printEventsTable()`, and `printAttendanceSummaryTable()` helpers, eliminating duplicated table-building loops across `NexusCampusApp`, `StudentCLI`, `CoordinatorCLI`, and `AdminCLI`.
   - Added `readPassword()` (uses the shared `BufferedReader` for reliable terminal/IDE compatibility), `readOptionalString()`, and `readValidated()`.
2. **`AuthCLI.java`**:
   - Integrated `ValidationUtil`, `SecurityService` brute-force lockout, `SessionContext` creation, roll-number uniqueness check, password confirmation, and `AuditLogger`.
   - Added `changePassword(SessionContext)` with current-password verification, strength validation, and reuse rejection.
3. **`StudentCLI.java`** (Added Options 11–14, UI style unchanged):
   - Option 11: **Search & Filter Events (Stream API)**
   - Option 12: **Withdraw Pending Club Request** (ownership + `PENDING` status check)
   - Option 13: **Export My Event Pass (.txt)** (ownership check + file persistence)
   - Option 14: **Change My Password**
4. **`CoordinatorCLI.java`** (Fixed ownership gaps + Added Options 5 enhancements, 9–10):
   - Applied `SecurityService` club/event/booking ownership checks to **all** coordinator actions (`viewClubRoster`, `createClubEvent`, `manageClubEvents`, `viewEventAttendees`, `markAttendance`, `exportAttendeesCsv`) and scoped `viewAttendanceStats` strictly to the coordinator's own clubs.
   - Option 5: Added **Edit Event** (with strict date validation) and **Cancel Event**.
   - Option 9: **Export Event Attendee Roster to CSV** (ownership-checked + CSV-sanitized).
   - Option 10: **Change My Password**.
5. **`AdminCLI.java`** (Added Options 10 upgrade, 11–13, security guards):
   - Option 10: **Export Full System Analytics** upgraded to `StreamReportService.exportExecutiveReportConcurrently()`.
   - Option 11: **Stream Analytics: Category Grouping & High-Demand Events**.
   - Option 12: **View Security & Activity Audit Log** (protected by Admin password re-authentication).
   - Option 13: **Change My Password**.
   - Added `preventSelfDemotion` in `manageUsers` and Admin password re-authentication (`requireAdminReauth`) before promoting a user to `ADMIN`, deleting a club, deleting an event, or viewing audit logs.

### Step 5: Automated Testing & Debugging Catch
- Created `src/com/nexus/test/NexusSelfTest.java` (pure JDK test runner, 14 tests across 5 categories).
- **Debugging Catch During First Run**: Test 11 failed (`expected=100.0, actual=80.0`) because `StreamReportService.findHighDemandEvents` chained `.reversed()` after `.thenComparingInt(...)`, which reversed the primary occupancy comparator back to ascending! Fixed to:
  ```java
  Comparator.comparingDouble(EventSummary::getOccupancyPercent)
      .thenComparingInt(EventSummary::getBookedCount)
      .reversed()
  ```
  Recompiled and re-ran: **14 PASSED, 0 FAILED**.

---

## 3. Architecture & Data-Flow Explanation

```
+-------------------------------------------------------------------------+
|                     PRESENTATION LAYER (com.nexus.cli)                  |
|  NexusCampusApp • ConsoleUtil • AuthCLI • StudentCLI • CoordCLI • Admin |
+------------------------------------+------------------------------------+
                                     | SessionContext + validated inputs
                                     v
+-------------------------------------------------------------------------+
|              SECURITY & SERVICE LAYER (security / service)              |
|  SecurityService (RBAC, Ownership, 5-Attempt Lockout, Re-Auth)          |
|  StreamReportService (Streams, Collectors.groupingBy, ExecutorService)  |
+------------------+-----------------------------------+------------------+
                   | JDBC Calls                        | File I/O (NIO)
                   v                                   v
+----------------------------------+  +-----------------------------------+
|  DATA ACCESS LAYER (dao / util)  |  |   FILE PERSISTENCE (util)         |
|  UserDAO • ClubDAO • EventDAO    |  |   AuditLogger -> logs/            |
|  MembershipDAO • BookingDAO      |  |   FilePersistenceUtil -> exports/ |
|  AttendanceDAO • ReportDAO       |  +-----------------------------------+
+------------------+---------------+
                   | MySQL Connector/J (PreparedStatement + FOR UPDATE)
                   v
+-------------------------------------------------------------------------+
|                       MYSQL 8.0 DATABASE (nexus)                        |
|   users • clubs • club_members • events • event_bookings • attendance   |
+-------------------------------------------------------------------------+
```

### Key Data Flows
1. **Authentication Flow**: `AuthCLI.login()` validates email format -> `SecurityService.checkLoginAllowed()` checks `ConcurrentHashMap` lockout -> `UserDAO.findByEmail()` fetches hash -> `PasswordUtil.verify()` runs constant-time PBKDF2 check -> creates `SessionContext` -> `AuditLogger.log()`.
2. **Transactional Seat Booking Flow**: `StudentCLI` checks event status & duplicate booking -> `BookingDAO.book()` sets `autoCommit=false` -> `SELECT capacity, status FROM events WHERE id=? FOR UPDATE` locks row -> counts bookings -> inserts row -> `commit()` (or `rollback()` on failure).
3. **Concurrent Reporting & File Flow**: `AdminCLI` triggers `StreamReportService.exportExecutiveReportConcurrently()` -> 3-thread `ExecutorService` queries KPIs, top clubs, and top events in parallel -> `BufferedWriter` writes timestamped report to `exports/` -> `AuditLogger` logs export.

---

## 4. Database Design Summary

| Table | Purpose | Key Constraints & Indexes |
|---|---|---|
| `users` | Student, Coordinator & Admin accounts | `PK(id)`, `UNIQUE(email)`, `UNIQUE(roll_no)`, `role ENUM`, `INDEX(role)` |
| `clubs` | OSA & OSL societies | `PK(id)`, `UNIQUE(name)`, `FK(coordinator_id -> users.id ON DELETE SET NULL)` |
| `club_members` | Join requests & roster status | `PK(id)`, `UNIQUE(user_id, club_id)`, `status ENUM('PENDING','APPROVED','REJECTED')`, cascading FKs |
| `events` | Club workshops & campus events | `PK(id)`, `FK(club_id -> clubs.id ON DELETE SET NULL)`, `status ENUM('OPEN','DONE','CANCELLED')` |
| `event_bookings` | Seat reservations | `PK(id)`, `UNIQUE(user_id, event_id)`, cascading FKs |
| `attendance` | Gate check-in records | `PK(id)`, `UNIQUE(booking_id)`, `status ENUM('PRESENT','ABSENT')`, cascading FK |

---

## 5. Observed Test Evidence (`NexusSelfTest`)

Compiled with `javac` (JDK 17) and executed via `java -cp "bin;lib/mysql-connector-j.jar" com.nexus.test.NexusSelfTest`:

```text
============================================================================
          NEXUS CAMPUS - Automated Verification & Self-Test Suite
============================================================================

[1] Input Validation & Sanitization Tests
  [PASS] Email validation normalizes valid @chitkara.edu.in address
  [PASS] Email validation rejects external domain and spaces
  [PASS] Roll number validation accepts 10 digits and rejects malformed input
  [PASS] Password strength policy enforces length, case, digit, special char
  [PASS] Strict calendar date validation rejects Feb 30 and past dates
  [PASS] CSV formula injection and filename traversal sanitization

[2] Password Hashing (PBKDF2WithHmacSHA256) Tests
  [PASS] Salted PBKDF2 hashing produces unique hashes and verifies correctly

[3] Security, RBAC & Account Lockout Tests
  [PASS] RBAC requireRole allows matching role and blocks unauthorized role
  [PASS] Admin self-demotion guard blocks demoting own active ADMIN account
  [PASS] Login brute-force protection locks account after 5 failures and resets on success

[4] Stream API Reporting & Collection Aggregation Tests
  [PASS] Stream filterAndSortEvents filters by keyword, seat availability, and popularity
  [PASS] Stream aggregateClubsByCategory groups clubs and sums members/events

[5] Concurrency & File Persistence Tests
  [PASS] Concurrent AuditLogger safely writes 200 lines across 10 threads without corruption
  [PASS] FilePersistenceUtil exports ticket pass and sanitized CSV attendees file

============================================================================
  TEST SUMMARY: 14 PASSED, 0 FAILED (Total: 14)
============================================================================
```

---

## 6. Code Walkthrough & Viva Preparation Q&A

1. **How does the project prevent overbooking when two students book the last seat simultaneously?**  
   In `BookingDAO.book()`, `Connection.setAutoCommit(false)` starts an explicit JDBC transaction and `SELECT capacity, status FROM events WHERE id=? FOR UPDATE` acquires an InnoDB row lock on that event row until `commit()` or `rollback()`, serializing concurrent seat checks.

2. **How are Java Collections and the Stream API used?**  
   `StreamReportService` converts DAO rows into typed `ClubSummary` and `EventSummary` objects via `.stream().map()`, filters and sorts open events with `.filter()` and `Comparator`, aggregates club metrics per category using `Collectors.groupingBy(..., LinkedHashMap::new, Collectors.toList())`, and calculates average occupancy using `mapToDouble().average()`.

3. **Where is Java Concurrency used besides database locking?**  
   - `StreamReportService.exportExecutiveReportConcurrently()` uses a 3-thread `ExecutorService` (`Future<T>`) to execute three analytical queries concurrently.  
   - `SecurityService` uses a `ConcurrentHashMap<String, AttemptRecord>` with per-record synchronization to track failed logins across threads.  
   - `AuditLogger` synchronizes file writes across threads using a dedicated `FILE_LOCK` monitor.

4. **What security checks protect the application?**  
   - `PBKDF2WithHmacSHA256` (65,536 iterations, 16-byte random salt, constant-time comparison).  
   - Strong password enforcement + 60-second lockout after 5 failed logins.  
   - `SessionContext` + `SecurityService` RBAC and ownership checks (preventing coordinators from accessing other clubs' rosters/events, and preventing students from cancelling/exporting others' tickets).  
   - Admin self-demotion block and password re-authentication before deleting clubs/events, granting `ADMIN`, or reading audit logs.  
   - Parameterized `PreparedStatement` queries everywhere (including the fixed `AttendanceDAO.summaryByEvent`) and CSV formula-injection sanitization.

5. **How to Compile and Run Locally**:
   ```powershell
   # Compile all sources
   $files = Get-ChildItem -Recurse src -Filter *.java | ForEach-Object { $_.FullName }
   javac -encoding UTF-8 -cp "lib/mysql-connector-j.jar" -d bin $files

   # Run automated self-test suite (no DB required)
   java -cp "bin;lib/mysql-connector-j.jar" com.nexus.test.NexusSelfTest

   # Run main interactive CLI application (requires MySQL 8.0 running with schema.sql)
   java -cp "bin;lib/mysql-connector-j.jar" com.nexus.NexusCampusApp
   ```
