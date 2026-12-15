-- ============================================================
-- NEXUS CAMPUS — Relational Database Schema (MySQL)
-- System: NEXUS CAMPUS (Campus Event & Student Activities System)
-- Pure JDBC Architecture • No Servlets • No Tomcat • No Frameworks
-- ============================================================

CREATE DATABASE IF NOT EXISTS nexus;
USE nexus;

-- 1. Users table (Auth, Roles & Sessions)
CREATE TABLE IF NOT EXISTS users (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  email         VARCHAR(150) NOT NULL UNIQUE,
  roll_no       VARCHAR(30)  NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role          ENUM('STUDENT','COORDINATOR','ADMIN') NOT NULL DEFAULT 'STUDENT',
  created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_users_role (role),
  INDEX idx_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. Clubs table (University Societies under OSA & OSL + Head of Club details)
CREATE TABLE IF NOT EXISTS clubs (
  id             INT AUTO_INCREMENT PRIMARY KEY,
  name           VARCHAR(150) NOT NULL UNIQUE,
  category       VARCHAR(100),
  description    TEXT,
  source         VARCHAR(20) DEFAULT 'OSA',
  image_url      VARCHAR(500),
  coordinator_id INT NULL,
  head_name      VARCHAR(120) NULL,
  head_info      VARCHAR(500) NULL,
  created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_clubs_category (category),
  INDEX idx_clubs_source (source),
  FOREIGN KEY (coordinator_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. Club Memberships table (Requests & Head Approvals)
CREATE TABLE IF NOT EXISTS club_members (
  id           INT AUTO_INCREMENT PRIMARY KEY,
  user_id      INT NOT NULL,
  club_id      INT NOT NULL,
  status       ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
  requested_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_user_club (user_id, club_id),
  INDEX idx_members_status (status),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. Events table (Campus Events & Workshops)
CREATE TABLE IF NOT EXISTS events (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  club_id     INT NULL,
  title       VARCHAR(200) NOT NULL,
  category    VARCHAR(100),
  event_date  DATE,
  event_time  VARCHAR(60),
  venue       VARCHAR(200),
  capacity    INT DEFAULT 0,  -- 0 means unlimited capacity
  description TEXT,
  status      ENUM('OPEN','DONE','CANCELLED') NOT NULL DEFAULT 'OPEN',
  image_url   VARCHAR(500),
  created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_events_date (event_date),
  INDEX idx_events_status (status),
  INDEX idx_events_club (club_id),
  FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. Event Bookings table (Seat Allocations & Registrations)
CREATE TABLE IF NOT EXISTS event_bookings (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT NOT NULL,
  event_id   INT NOT NULL,
  booked_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_user_event (user_id, event_id),
  INDEX idx_bookings_user (user_id),
  INDEX idx_bookings_event (event_id),
  FOREIGN KEY (user_id)  REFERENCES users(id)  ON DELETE CASCADE,
  FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. Event Attendance table (Gate Check-in & Verification)
CREATE TABLE IF NOT EXISTS attendance (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  booking_id INT NOT NULL UNIQUE,
  status     ENUM('PRESENT','ABSENT') NOT NULL DEFAULT 'ABSENT',
  marked_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_attendance_status (status),
  FOREIGN KEY (booking_id) REFERENCES event_bookings(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 7. Event Waitlist table (FIFO Queue for Full Events with Auto-Promotion)
CREATE TABLE IF NOT EXISTS event_waitlist (
  id        INT AUTO_INCREMENT PRIMARY KEY,
  user_id   INT NOT NULL,
  event_id  INT NOT NULL,
  joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_waitlist_user_event (user_id, event_id),
  INDEX idx_waitlist_event (event_id, joined_at),
  FOREIGN KEY (user_id)  REFERENCES users(id)  ON DELETE CASCADE,
  FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 8. Event Feedback & Ratings table (1-5 Stars + Review)
CREATE TABLE IF NOT EXISTS event_feedback (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT NOT NULL,
  event_id   INT NOT NULL,
  rating     TINYINT NOT NULL,
  comment    VARCHAR(500),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uq_feedback_user_event (user_id, event_id),
  INDEX idx_feedback_event (event_id),
  FOREIGN KEY (user_id)  REFERENCES users(id)  ON DELETE CASCADE,
  FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 9. Campus & Club Announcements table (Notice Board)
CREATE TABLE IF NOT EXISTS announcements (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  club_id    INT NULL,  -- NULL means Campus-Wide Admin Announcement
  author_id  INT NULL,
  title      VARCHAR(150) NOT NULL,
  message    TEXT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_ann_club (club_id),
  INDEX idx_ann_created (created_at),
  FOREIGN KEY (club_id)   REFERENCES clubs(id) ON DELETE CASCADE,
  FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 10. In-App Student Notifications table
CREATE TABLE IF NOT EXISTS notifications (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT NOT NULL,
  message    VARCHAR(500) NOT NULL,
  is_read    BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_notif_user_read (user_id, is_read),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
