# NEXUS CAMPUS — Features, Architecture, Credentials & Technical Documentation

> **Project**: NEXUS CAMPUS (Campus Event, Club & Student Activities CLI System)  
> **Technology Stack**: Pure Java 17 (JDK 17) + Pure JDBC (`java.sql.*`) + MySQL 8.0 + MySQL Connector/J (`lib/mysql-connector-j.jar`)  
> **Architecture**: 100% Command Line Interface (CLI) — No Servlets, No Tomcat, No Spring Boot, No Hibernate/JPA, No Frontend Web Server.

---

## 1. Accounts & Credentials (Admin, Coordinator, Club Heads & Students)

### 1.1 Administrative & Coordinator Accounts (Privileged Roles)
Only **`ADMIN`** and **`COORDINATOR`** roles can perform administrative or club-management operations. Public self-registration strictly assigns **`STUDENT`** only.

| Role | Scope & Authority | Email | Password |
|---|---|---|---|
| **ADMIN** *(Sole Admin Account)* | Full site-wide administration (`AdminCLI`): KPI dashboard, user search/roles/unlock, club CRUD, assigning Club Heads & info, all pending memberships oversight, campus events, announcements, reports, audit logs | `admin@chitkara.edu.in` | `Admin@123` |
| **COORDINATOR** *(Campus Coordinator)* | Manages assigned club (`Nexera A.I`), approves/rejects pending members, posts club announcements, creates events, marks attendance | `coordinator@chitkara.edu.in` | `Coord@123` |
| **COORDINATOR** *(Demo Club Head 1)* | Head of `C2S2 DHWANI CLUB` (Aarav Mehta) & `C2S2 THE BHANGRA REGIMENT CLUB` (Simranjeet Gill) | `dhwani.lead@chitkara.edu.in` | `Coord@123` |
| **COORDINATOR** *(Demo Club Head 2)* | Head of `Code2Chill` (Riya Kapoor) | `chill.lead@chitkara.edu.in` | `Coord@123` |

### 1.2 Per-Club Head Accounts (All 80 Clubs)
Every club in the database has a dedicated **Head of Club** (`head_name`, `head_info`, and a `COORDINATOR` login linked via `clubs.coordinator_id`):
- **Default password for all auto-provisioned Club Head accounts**: `Coord@123`
- **Email pattern**: `head.<clubslug><clubId>@chitkara.edu.in` (for example, `head.c2s2natrajclub4@chitkara.edu.in` for Club #4 `C2S2 NATRAJ CLUB`, `head.c2s2custodyclu5@chitkara.edu.in` for Club #5 `C2S2 CUSTODY CLUB`).
- **How to view any club's exact Head Name, Head Email, and Head Info in the CLI**:
  - From Public Menu: **Option 3** (`Public Directory`) -> enter a **Club ID**.
  - From Student Portal: **Option 3** (`View Club Details & Head of Club Info`).
  - From Admin Portal: **Option 3** (`Club Administration -> List All Clubs` or `View Club & Head Details`).

### 1.3 Sample Student Accounts
| Role | Name | Email | Password | Roll No |
|---|---|---|---|---|
| **STUDENT** | Lakshita | `lakshita@chitkara.edu.in` | `Student@123` | `2310990001` |
| **STUDENT** | Rohit Verma | `rohit@chitkara.edu.in` | `Student@123` | `2310990002` |
| **STUDENT** | Legacy/Seeded Students (e.g. `ishaan.dhwani5@chitkara.edu.in`, `student1_1@chitkara.edu.in`) | `... @chitkara.edu.in` | `Student@123` | Auto-hashed on startup |

---

## 2. Authentication Fixes & Security Design

### 2.1 Why Login Previously Failed on Valid Credentials & How It Was Fixed
1. **Plaintext Seeded Passwords**: SQL-seeded user rows (such as `seed_chitkara_data.sql` rows like `ishaan.dhwani5@chitkara.edu.in`) stored raw plaintext (`Student@123`) in `password_hash`, which caused `PasswordUtil.verify()` (strict PBKDF2 `salt:hash:iterations` verification) to return `false`.
   - **Fix**: `DatabaseBootstrap.repairUnhashedPasswords()` automatically detects any user row whose `password_hash` is not in valid PBKDF2 format (`!PasswordUtil.isValidFormat(...)`) on startup and hashes it using `PasswordUtil.hash(...)`.
2. **Email Normalization & Case Sensitivity**:
   - **Fix**: `UserDAO.findByEmail()` trims whitespace, lowercases input, and queries `WHERE LOWER(TRIM(email)) = ?` so mixed-case or whitespace-padded emails always resolve cleanly.
3. **Missing `coordinator@chitkara.edu.in` Account**:
   - **Fix**: `DatabaseBootstrap` provisions `coordinator@chitkara.edu.in` (`Coord@123`) as a `COORDINATOR` assigned to `Nexera A.I`.
4. **Null-Safe Password Reading & Verification**:
   - **Fix**: `AuthCLI.login()` safely extracts `passwordHash` and enforces `SecurityService` brute-force lockout (5 attempts -> 60s cooldown) plus Admin unlock capability (`SecurityService.unlockAccount()`).

### 2.2 Strict Role-Based Access Control (RBAC)
- **`ADMIN` (`AdminCLI`)**: Exclusive access to system-wide admin operations. Only 1 `ADMIN` account is provisioned (`admin@chitkara.edu.in`). Granting `ADMIN`, resetting passwords, deleting clubs/events, and reading security audit logs require **Admin Password Re-Authentication**, and `SecurityService.preventSelfDemotion()` stops an Admin from demoting themselves.
- **`COORDINATOR` / Club Head (`CoordinatorCLI`)**: Strictly blocked from `AdminCLI`. Every club/event/booking/attendance action verifies ownership via `SecurityService.requireClubCoordinator()`, `requireEventCoordinator()`, and `requireBookingCoordinator()`.
- **`STUDENT` (`StudentCLI`)**: Public registration (`AuthCLI.register()`) hardcodes role to `STUDENT`. Booking cancellations and membership withdrawals verify ownership via `requireBookingOwner()` and `requirePendingMembershipOwner()`.

---

## 3. Complete Feature Breakdown

### 3.1 Public Features (No Login Required)
1. **Sign In & Student Self-Registration**: PBKDF2-salted authentication + strength-validated student signup (`>=8` chars, upper, lower, digit, special char, `@chitkara.edu.in` email, 10-digit roll number).
2. **Public Clubs & Heads Directory**: Browse all 80 OSA & OSL clubs with Head of Club name, member counts, and inspect full **Head Name, Head Email, and Head Info** for any Club ID.
3. **Public Events Calendar & Ratings**: View open campus events, remaining seats, average star ratings, and student reviews.
4. **Campus Notice Board**: View latest campus-wide and club-level announcements.
5. **Architecture & Tech Info Screen**: Displays runtime stack summary.

### 3.2 Club Head / Coordinator Features (`CoordinatorCLI`)
1. **My Managed Clubs & Head Info**: View assigned clubs, Head Name, Head Info, pending request count, and member counts.
2. **Update Club Head Name & Info**: Customize the displayed Head Name, designation, department/year, contact, and bio for the managed club.
3. **Review & Approve Pending Members**:
   - View all `PENDING` join requests for managed clubs.
   - **Single Request Decision**: Approve or reject an individual Request ID.
   - **Bulk Approve All**: Approve all pending requests for a club in one step.
   - Automatically sends an in-app notification to each approved/rejected student.
4. **Approved Roster Management & CSV Export**: View approved members, remove a member (with notification & audit log), or export the club member roster to a formula-safe `.csv` file.
5. **Club Announcements**: Post and view notices scoped to the club.
6. **Event Lifecycle Management**: Create events (with strict `uuuu-MM-dd` validation), edit details, mark `DONE`, re-open `OPEN`, or `CANCELLED` (notifying all booked students).
7. **Attendee Bookings & FIFO Waitlist View**: View ticket holders and ordered waitlist queue for each event.
8. **Gate Attendance Marking**: Mark `PRESENT` / `ABSENT` with SQL `ON DUPLICATE KEY UPDATE` upsert.
9. **Attendance Analytics & Feedback Reviews**: View turnout `%` and read student star ratings/reviews for club events.
10. **Export Event Attendee Roster (CSV)** & **Change Password**.

### 3.3 Student Features (`StudentCLI`)
1. **Digital Profile & Session Info**: View session ID, login timestamp, user ID, roll number, and role.
2. **Club Exploration & Head Info**: Filter clubs by OSA / OSL / keyword (including Head name) and view full Club Details + Head Info + Club Announcements.
3. **Club Membership Requests & Withdrawal**: Request to join any club (starts as `PENDING` for Club Head approval) and withdraw still-`PENDING` requests.
4. **Atomic Seat Booking & FIFO Waitlist Join**:
   - Books seats inside a MySQL transaction (`SELECT ... FOR UPDATE`) to prevent overbooking under concurrency.
   - If an event is full, prompts the student to join the **FIFO Event Waitlist**.
5. **Booking Cancellation with Automatic Waitlist Promotion**:
   - Cancelling a booking inside `BookingDAO.cancelAndPromoteWaitlist()` atomically promotes the earliest waitlisted student into a confirmed ticket pass and pushes an in-app notification to them.
6. **Smart Event Search & Filter (Java Stream API)**: Filter open events by keyword and seat availability, sorted by date or popularity.
7. **Notifications Center**: Displays unread badge on the Student menu, lists notifications (approvals, waitlist promotions, cancellations), and marks all read.
8. **Event Waitlist Manager**: View waitlisted events and leave a waitlist.
9. **Event Feedback & Ratings**: Submit 1–5 star ratings and comments for booked events, and view event reviews.
10. **Campus & Club Notice Board**: View latest announcements.
11. **Exports**: Export printable `.txt` Event Ticket Passes and a **Co-Curricular Activity Summary (`.txt`)** (clubs joined, events booked, attendance count, reviews posted).
12. **Change Password**.

### 3.4 Executive Admin Features (`AdminCLI` — Strictly `ADMIN` Only)
1. **Health Dashboard KPIs**: Real-time counts for users by role, OSA/OSL clubs, open/done events, bookings, attendance (`PRESENT`/`ABSENT`), and memberships (`PENDING`/`APPROVED`/`REJECTED`).
2. **User Directory, Search, Role Control & Account Unlock**: Filter/search 560+ users by keyword or role, promote/demote roles (with self-demotion guard & re-auth for `ADMIN`), reset passwords, and clear brute-force lockouts (`SecurityService.unlockAccount`).
3. **Club CRUD**: List all clubs with Head Name & Head Email, inspect details, create/update clubs (including `head_name` & `head_info`), and delete clubs (re-auth protected).
4. **Assign Club Head & Update Head Info**: Link any user (auto-upgrading `STUDENT` -> `COORDINATOR`) as a club's Head, customize their Head Name & Info, and notify them.
5. **All-Clubs Pending Membership Oversight**: View and approve/reject pending requests across any club as an Admin fallback.
6. **Campus Events Oversight**: View all events, change status (`OPEN`/`DONE`/`CANCELLED`), or delete events (re-auth protected).
7. **Campus-Wide Announcements Management**: Broadcast campus-wide notices or delete announcements by ID.
8. **Analytical Reports**: Top Clubs by Membership, Top Events by Bookings & **Top-Rated Events by Student Reviews**, Campus Attendance Turnout `%`, and Club Membership Breakdown.
9. **Concurrent Executive Report Export (`ExecutorService`)**: Uses a 3-thread pool (`Executors.newFixedThreadPool(3)`) + `Future` to run KPI, top-clubs, and top-events queries in parallel and write a timestamped report in `exports/`.
10. **Java Stream API Insights**: Category grouping (`Collectors.groupingBy`), high-demand capped events (`>= 75%` occupancy), and campus average occupancy.
11. **Security & Activity Audit Log Viewer** (re-auth protected) & **Change Password**.

---

## 4. Technologies, Libraries & Project Structure

### 4.1 Technology & APIs Used
- **Language**: Java SE 17 (records/switch expressions, `java.time`, `ExecutorService`, Streams & Lambdas).
- **Database**: MySQL 8.0 (`InnoDB`, foreign keys, unique composite constraints, row-level `SELECT ... FOR UPDATE`).
- **JDBC Driver**: `mysql-connector-j.jar` (`com.mysql.cj.jdbc.Driver`, loaded directly or dynamically via `URLClassLoader` + `DriverShim` in `DBUtil`).
- **Cryptography**: `javax.crypto.SecretKeyFactory` (`PBKDF2WithHmacSHA256`, 16-byte `SecureRandom` salt, 65,536 iterations, constant-time comparison).
- **File I/O & Security**: `java.nio.file.Files` + `BufferedWriter`/`BufferedReader` with CSV formula neutralization (`=`, `+`, `-`, `@`, `\t`) and filename path-traversal sanitization.
- **Concurrency**: `ConcurrentHashMap` + per-record synchronization for login lockout, `synchronized` `AuditLogger`, JDBC transactions for seat booking & waitlist promotion, and `ExecutorService` for parallel report generation.

### 4.2 Package & File Architecture
- `com.nexus.NexusCampusApp` — Main entry point & Public CLI Menu
- `com.nexus.cli` — `AuthCLI`, `StudentCLI`, `CoordinatorCLI`, `AdminCLI`, `ConsoleUtil`
- `com.nexus.dao` — `UserDAO`, `ClubDAO`, `MembershipDAO`, `EventDAO`, `BookingDAO`, `AttendanceDAO`, `WaitlistDAO`, `FeedbackDAO`, `AnnouncementDAO`, `NotificationDAO`, `ReportDAO`
- `com.nexus.model` — `Role`, `SessionContext`, `ClubSummary`, `EventSummary`
- `com.nexus.security` — `SecurityService`
- `com.nexus.service` — `StreamReportService`
- `com.nexus.exception` — `NexusException`, `AuthorizationException`, `ValidationException`
- `com.nexus.util` — `DBUtil`, `DatabaseBootstrap`, `PasswordUtil`, `ValidationUtil`, `AuditLogger`, `FilePersistenceUtil`
- `com.nexus.test` — `NexusSelfTest`
- `database/` — `schema.sql`, `seed_chitkara_data.sql`

---

## 5. Relational Database Schema (10 Tables)

1. `users` (`id`, `name`, `email`, `roll_no`, `password_hash`, `role`, `created_at`)
2. `clubs` (`id`, `name`, `category`, `description`, `source`, `image_url`, `coordinator_id`, `head_name`, `head_info`, `created_at`)
3. `club_members` (`id`, `user_id`, `club_id`, `status`, `requested_at`)
4. `events` (`id`, `club_id`, `title`, `category`, `event_date`, `event_time`, `venue`, `capacity`, `description`, `status`, `image_url`, `created_at`)
5. `event_bookings` (`id`, `user_id`, `event_id`, `booked_at`)
6. `attendance` (`id`, `booking_id`, `status`, `marked_at`)
7. `event_waitlist` (`id`, `user_id`, `event_id`, `joined_at`)
8. `event_feedback` (`id`, `user_id`, `event_id`, `rating`, `comment`, `created_at`)
9. `announcements` (`id`, `club_id`, `author_id`, `title`, `message`, `created_at`)
10. `notifications` (`id`, `user_id`, `message`, `is_read`, `created_at`)

---

## 6. Build, Run & Verification Commands

From the project folder (`NEXUS - JAVA`):

```powershell
# 1. Compile all Java sources
$files = (Get-ChildItem -Recurse src -Filter *.java).FullName
javac -encoding UTF-8 -cp "lib/mysql-connector-j.jar" -d bin $files

# 2. Run Automated Self-Test Suite (15 tests)
java -cp "bin;lib/mysql-connector-j.jar" com.nexus.test.NexusSelfTest

# 3. Run the CLI Application
java -cp "bin;lib/mysql-connector-j.jar" com.nexus.NexusCampusApp
```
