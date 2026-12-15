package com.nexus.util;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AuditLogger — Thread-safe file persistence for security & operational audit events.
 * Uses synchronized writes to prevent interleaved log lines under concurrent threads.
 */
public final class AuditLogger {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Object FILE_LOCK = new Object();
    private static Path logPath = Paths.get("logs", "nexus_audit.log");

    private AuditLogger() {}

    /** Allows tests to redirect the audit log to an isolated temporary path. */
    public static void setLogPath(Path customPath) {
        synchronized (FILE_LOCK) {
            logPath = customPath;
        }
    }

    public static Path getLogPath() {
        synchronized (FILE_LOCK) {
            return logPath;
        }
    }

    /** Appends a structured audit entry safely across concurrent callers. */
    public static void log(String level, String actor, String action, String details) {
        String safeActor = clean(actor);
        String safeAction = clean(action);
        String safeDetails = clean(details);
        String line = String.format("%s | %-5s | %-28s | %-22s | %s",
            LocalDateTime.now().format(TS_FMT), level, safeActor, safeAction, safeDetails);

        synchronized (FILE_LOCK) {
            try {
                Path parent = logPath.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                try (BufferedWriter bw = Files.newBufferedWriter(
                        logPath, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                    bw.write(line);
                    bw.newLine();
                }
            } catch (IOException ignored) {
                // Logging must never crash primary application transactions
            }
        }
    }

    /** Reads the latest N audit lines, optionally filtered by keyword/level via Stream API. */
    public static List<String> readRecent(String filterKeyword, int limit) throws IOException {
        synchronized (FILE_LOCK) {
            if (!Files.exists(logPath)) {
                return Collections.emptyList();
            }
            String kw = (filterKeyword == null) ? "" : filterKeyword.trim().toLowerCase();
            List<String> matched;
            try (BufferedReader br = Files.newBufferedReader(logPath, StandardCharsets.UTF_8)) {
                matched = br.lines()
                    .filter(line -> kw.isEmpty() || line.toLowerCase().contains(kw))
                    .collect(Collectors.toList());
            }
            if (limit <= 0 || matched.size() <= limit) {
                return matched;
            }
            return matched.subList(matched.size() - limit, matched.size());
        }
    }

    private static String clean(String s) {
        if (s == null || s.trim().isEmpty()) return "-";
        return s.replaceAll("[\\r\\n|]+", " ").trim();
    }
}
