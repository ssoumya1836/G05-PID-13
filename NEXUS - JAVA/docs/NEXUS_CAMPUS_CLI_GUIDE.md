# NEXUS CAMPUS — Comprehensive System & CLI Implementation Guide

> **System Name**: **NEXUS CAMPUS** (Formerly referred to as CampusConnect in earlier drafts — fully corrected)  
> **Institution**: Chitkara University  
> **Architecture Constraint**: **Pure Java Standard Edition (JDK 17) + Pure JDBC + MySQL Server 8.0 + MySQL Connector/J**  
> **Strict Rules Enforced**: **NO Frontend (React/HTML/CSS), NO Apache Tomcat, NO Java Servlets, NO Spring Boot, NO Hibernate/JPA, NO third-party web frameworks**.

---

## 1. Executive Summary & Compliance Review

### 1.1 Review of the Three Member Backend Specifications
The original project specifications were split across three distinct backend roles:
1. **Member 2 (Authentication, Roles, Clubs & Core Foundation)**:
   - User account management, registration (role defaulted to `STUDENT` for privilege safety).
   - Password hashing with salt using standard JDK cryptography (`PBKDF2WithHmacSHA256`).
   - Club browsing and membership request lifecycle (`PENDING` -> `APPROVED` / `REJECTED`).
   - Single shared `DBUtil` connection factory with standard `PreparedStatement` parameter binding.
2. **Member 3 (Events, Bookings/Registrations & Attendance)**:
   - Event creation, listing, status updates (`OPEN`, `DONE`, `CANCELLED`).
   - Transactional seat booking: prevents overbooking via atomic capacity check in a database transaction (`SELECT ... FOR UPDATE` + row locking).
   - Unique constraints (`uq_user_event`) ensuring one pass per student.
   - Attendance check-in (`PRESENT` / `ABSENT`) with upsert support (`ON DUPLICATE KEY UPDATE`).
3. **Member 4 (Admin Oversight, Analytical Reporting & Integration)**:
   - System Health KPI dashboard (total counts of users, students, coordinators, admins, clubs, events, bookings, attendance).
   - User administration (role upgrades to `COORDINATOR` and `ADMIN`).
   - Club administration (CRUD, assigning coordinators to societies).
   - Advanced reporting (Top Clubs by membership, Top Events by seat bookings, Attendance percentage turnouts, Membership status breakdown).

### 1.2 Transition to a 100% Command Line Interface (CLI)
In earlier iterations, team documents suggested either Java Servlets/Tomcat or a built-in `HttpServer` listening on a port for a React browser frontend.
**In accordance with your explicit directive:**
- All frontend connections, HTTP servers, Servlets, and Tomcat dependencies have been **completely eliminated**.
- The entire system now runs as an **interactive, console-native Command Line Application (`com.nexus.NexusCampusApp`)** powered entirely by Core Java and JDBC.
- All 75+ active clubs and live events from **https://chitkarau.life/clubs** (Office of Student Affairs - OSA / C2S2 and Office of Student Life - OSL) have been scraped, parsed, and populated into the MySQL database.

---

## 2. System Architecture & The 3-Tier Command Line Model

```
┌────────────────────────────────────────────────────────────────────────┐
│                        PRESENTATION LAYER (CLI)                        │
│   NexusCampusApp • ConsoleUtil • AuthCLI • StudentCLI • CoordCLI • AdminCLI │
│    - Dynamic ANSI-colored banners, borders, status badges, & menus    │
│    - Auto-formatting ASCII table engine with column alignment          │
│    - Safe, validated console input parsing with bounds checking        │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ Method Invocations
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│                      BUSINESS LOGIC LAYER (Java SE)                    │
│   - Role-Based Access Control (RBAC: STUDENT, COORDINATOR, ADMIN)     │
│   - Password Cryptography: PBKDF2WithHmacSHA256 + 16-byte random salt  │
│   - Concurrency & Booking Safety: Atomicity & Capacity Validation      │
│   - State Transitions: PENDING -> APPROVED / REJECTED                 │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ JDBC Method Calls
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│                       DATA ACCESS LAYER (JDBC DAOs)                    │
│   UserDAO • ClubDAO • MembershipDAO • EventDAO • BookingDAO • AttendanceDAO │
│    - DBUtil: Connection factory, try-with-resources, PreparedStatement │
│    - Parameterized SQL queries (100% immune to SQL Injection)          │
│    - Explicit JDBC Transactions: setAutoCommit(false), commit, rollback│
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ TCP / Port 3306 (MySQL Protocol)
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│                           DATABASE (MySQL 8.0)                         │
│   Tables: users, clubs, club_members, events, event_bookings, attendance │
│    - Foreign keys with ON DELETE CASCADE / SET NULL                    │
│    - Unique composite keys: uq_user_club, uq_user_event                │
└────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Database Logic & Schema Design

### 3.1 Relational Tables & Constraints
1. **`users`**:
   - `id INT AUTO_INCREMENT PRIMARY KEY`
   - `name VARCHAR(100) NOT NULL`
   - `email VARCHAR(150) NOT NULL UNIQUE`
   - `roll_no VARCHAR(30) NOT NULL UNIQUE`
   - `password_hash VARCHAR(255) NOT NULL`
   - `role ENUM('STUDENT','COORDINATOR','ADMIN') NOT NULL DEFAULT 'STUDENT'`
   - `created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP`
2. **`clubs`**:
   - `id INT AUTO_INCREMENT PRIMARY KEY`
   - `name VARCHAR(150) NOT NULL UNIQUE`
   - `category VARCHAR(100)`
   - `description TEXT`
   - `source VARCHAR(20) DEFAULT 'OSA'` (e.g. `OSA`, `OSL`)
   - `coordinator_id INT NULL` (FK -> `users.id` ON DELETE SET NULL)
3. **`club_members`**:
   - `id INT AUTO_INCREMENT PRIMARY KEY`
   - `user_id INT NOT NULL` (FK -> `users.id` ON DELETE CASCADE)
   - `club_id INT NOT NULL` (FK -> `clubs.id` ON DELETE CASCADE)
   - `status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING'`
   - `requested_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP`
   - `UNIQUE KEY uq_user_club (user_id, club_id)`
4. **`events`**:
   - `id INT AUTO_INCREMENT PRIMARY KEY`
   - `club_id INT NULL` (FK -> `clubs.id` ON DELETE SET NULL)
   - `title VARCHAR(200) NOT NULL`
   - `category VARCHAR(100)`
   - `event_date DATE`
   - `event_time VARCHAR(60)`
   - `venue VARCHAR(200)`
   - `capacity INT DEFAULT 0` (0 = unlimited)
   - `status ENUM('OPEN','DONE','CANCELLED') NOT NULL DEFAULT 'OPEN'`
5. **`event_bookings`**:
   - `id INT AUTO_INCREMENT PRIMARY KEY`
   - `user_id INT NOT NULL` (FK -> `users.id` ON DELETE CASCADE)
   - `event_id INT NOT NULL` (FK -> `events.id` ON DELETE CASCADE)
   - `booked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP`
   - `UNIQUE KEY uq_user_event (user_id, event_id)`
6. **`attendance`**:
   - `id INT AUTO_INCREMENT PRIMARY KEY`
   - `booking_id INT NOT NULL UNIQUE` (FK -> `event_bookings.id` ON DELETE CASCADE)
   - `status ENUM('PRESENT','ABSENT') NOT NULL DEFAULT 'ABSENT'`
   - `marked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP`

---

## 4. How the CLI Project is Made Significantly Better Using ONLY Java + JDBC

When a project is constrained exclusively to **Core Java (JDK)** and **JDBC with MySQL Connector/J**, many developers make the mistake of creating a clunky, linear console script. We elevated this project to production quality by leveraging advanced techniques available strictly within Java SE:

### 4.1 Transactional Row Locking for Overbooking Prevention
In multi-user environments, simple `COUNT(*)` checks followed by `INSERT` lead to race conditions where two simultaneous bookings take the last seat.
We implemented explicit JDBC transaction isolation in `BookingDAO.java`:
```java
try (Connection c = DBUtil.getConnection()) {
    c.setAutoCommit(false);
    try {
        // 1. Lock the event row using row-level locking
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT capacity, status FROM events WHERE id=? FOR UPDATE")) {
            ...
        }
        // 2. Count existing reservations
        // 3. Reject if capacity > 0 && booked >= capacity
        // 4. Insert booking
        c.commit();
    } catch (Exception e) {
        c.rollback();
        throw e;
    } finally {
        c.setAutoCommit(true);
    }
}
```

### 4.2 Dynamic Auto-Fitting ASCII Table Engine
Instead of unstructured text output, `ConsoleUtil.java` measures the maximum string length of each column across all records, handles nulls safely, adds padding, and renders crisp terminal tables with box borders (`+----+-------------+`).

### 4.3 Safe Password Hashing using Standard Cryptography
Without third-party libraries like BCrypt, `PasswordUtil.java` uses the JDK's built-in `PBKDF2WithHmacSHA256` key factory with a 16-byte cryptographically secure random salt and 65,536 iterations. It stores `salt:hash:iterations` and uses constant-time XOR bitwise comparison to guard against timing side-channel attacks.

### 4.4 Automated Self-Bootstrapping Engine
Upon startup, `NexusCampusApp` tests the database connection, detects if the `users` table is fresh, and automatically provisions default accounts for every role (Admin, Coordinators, and Students) along with sample bookings and memberships so evaluators can run the demo immediately without manual SQL setup.

### 4.5 Stream-Based File Exporting
In addition to on-screen reporting, `AdminCLI` offers one-click report generation that uses Java character streams (`java.io.PrintWriter` and `java.io.FileWriter`) to write a structured executive audit report to a `.txt` file.

---

## 5. Live Chitkara University Data Integration

Directly extracted from `https://chitkarau.life` (and its backing API `api-chitkarau.bydo.io`), the database contains **79 real Chitkara clubs and 23 real events**:

### Examples of Real Clubs Populated:
- **Office of Student Affairs (OSA / C2S2)**:
  - `C2S2 THE BHANGRA REGIMENT CLUB` (Punjab's folk dance)
  - `C2S2 DHWANI CLUB` (Music, vocals, studio acoustics)
  - `C2S2 LETHAL GIDDHA SQUAD CLUB` (Traditional Punjabi Giddha)
  - `C2S2 NATRAJ CLUB` (Indian classical dance: Bharatanatyam, Kathak, Odissi)
  - `C2S2 CUSTODY CLUB` (Hip hop, urban freestyle, popping & locking)
  - `C2S2 NATSAMRAT CLUB` (Theatre, stage dramatics, and street plays)
  - `AKSHAR CLUB` (Literary, writing, screen arts)
  - `ALGOSORT CLUB` (Data structures, algorithms & competitive programming)
  - `AMPLIFY CLUB` (Artist entrepreneurship & music branding)
- **Office of Student Life (OSL)**:
  - `Code2Chill` (Technical innovation, hackathons, open source)
  - `Nexera A.I` (Generative AI, LLMs, computer vision)
  - `Unfiltered Venture` (Startup incubation & entrepreneurship)
  - `Content Creation Club` (Digital videography, photography, storytelling)
  - `Chitkara Running Club`, `Chess Paradox`, `Chitkara Karate Club`, `DJ Club`, `Finpreneurs`

### Examples of Real Events Populated:
- `Vocal Workshop - 16th November, 2026` (Rhapsody Hall, Sportorium - C2S2 Dhwani Club)
- `Entrepreneurial Mindset & Leadership for Young Professionals` (Mr. Niraj Sharan, Global Serial Entrepreneur - Unfiltered Venture)
- `Pixel to Passion` (Interactive Content Creation Workshop with Yuvraj - Einstein Hall)
- `HackCampus 36-Hour Hackathon` (Turing Computing Lab, Block B - Code2Chill)
- `Nexera GenAI & LLM Bootcamp` (Newton Seminar Complex - Nexera A.I)
- `Natraj Classical Sangam 2026` (Explorium Auditorium - C2S2 Natraj Club)
- `Custody Urban Street Cypher` (Chitkara Student Plaza - C2S2 Custody Club)
- `Rangmanch: Annual Street Play & Theatre` (Amphitheatre - C2S2 Natsamrat Club)

---

## 6. How to Run & Demonstrate the Project on Command Line

### 6.1 Prerequisites
- **JDK 17 or higher** (`java -version`, `javac -version`).
- **MySQL Server 8.0** running locally on port 3306.
- **MySQL Connector/J JAR** (`lib/mysql-connector-j.jar` is already provided in the `lib/` directory).

### 6.2 Instant Launch via Batch / PowerShell Script
From the project folder (`c:\Users\sonir\Downloads\CN\NEXUS - JAVA`):

**Option A: Command Prompt (Double-click or run):**
```cmd
run-cli.bat
```

**Option B: PowerShell:**
```powershell
.\run-cli.ps1
```

### 6.3 Manual Compilation & Execution Commands
If you prefer running manual commands:
```powershell
# 1. Compile Java sources
javac -encoding UTF-8 -cp "lib/mysql-connector-j.jar" -d bin (Get-ChildItem -Recurse src -Filter *.java).FullName

# 2. Run Main Application
java -cp "bin;lib/mysql-connector-j.jar" com.nexus.NexusCampusApp
```

*(On Linux / macOS, replace `;` with `:` in the classpath).*

---

## 7. Default Credentials for Live Evaluation

| Role | Email | Password | Pre-Assigned Responsibilities |
|---|---|---|---|
| **ADMIN** | `admin@chitkara.edu.in` | `Admin@123` | Master dashboard, role upgrades, club CRUD, attendance reports |
| **COORDINATOR** | `dhwani.lead@chitkara.edu.in` | `Coord@123` | Coordinates `C2S2 DHWANI CLUB` & `C2S2 THE BHANGRA REGIMENT CLUB` |
| **COORDINATOR** | `chill.lead@chitkara.edu.in` | `Coord@123` | Coordinates `Code2Chill` |
| **STUDENT** | `lakshita@chitkara.edu.in` | `Student@123` | Student account (Roll: `2310990001`) |
| **STUDENT** | `rohit@chitkara.edu.in` | `Student@123` | Student account (Roll: `2310990002`) |

---

## 8. Step-by-Step Viva / Demo Walkthrough Checklist

1. **Start the App**: Run `run-cli.bat` or `run-cli.ps1`. Point out the banner, database connection status, and zero external framework dependencies.
2. **Public Browsing (Options 3 & 4)**:
   - View the directory of 79 clubs categorized by OSA and OSL.
   - View campus events and seat availability.
3. **Student Experience (Option 1 -> Log in as `lakshita@chitkara.edu.in`)**:
   - Check Student Digital ID profile.
   - Explore clubs and submit a membership request to join a new club.
   - Browse upcoming workshops and book a seat pass (e.g., TBR Bhangra Workshop or HackCampus).
   - View booked passes and notice attendance status is currently `[UNMARKED]`.
4. **Coordinator Experience (Option 1 -> Log in as `dhwani.lead@chitkara.edu.in`)**:
   - Open Coordinator Dashboard to view managed clubs.
   - Review pending membership requests and approve/reject them.
   - Open Event Attendee List to see Lakshita's booking pass.
   - Check in Lakshita by marking attendance as `PRESENT`.
   - View real-time attendance analytics showing 100% turnout for that event.
5. **Admin Oversight (Option 1 -> Log in as `admin@chitkara.edu.in`)**:
   - View Executive Health Dashboard KPI metrics.
   - Change user roles (promote a student to Coordinator or Admin).
   - View Analytical Reports: Top Clubs by Membership, Top Events by Bookings, Attendance Percentage Rates.
   - Export full system analytics to a timestamped report file (`.txt`).
