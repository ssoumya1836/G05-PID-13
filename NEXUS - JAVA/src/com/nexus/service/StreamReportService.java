package com.nexus.service;

import com.nexus.dao.ReportDAO;
import com.nexus.model.ClubSummary;
import com.nexus.model.EventSummary;
import com.nexus.util.AuditLogger;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * StreamReportService — Java Stream API analytics, Collection grouping,
 * and ExecutorService concurrent executive report generation.
 */
public final class StreamReportService {

    private StreamReportService() {}

    public static final class CategoryMetrics {
        public final String category;
        public final long clubCount;
        public final int totalMembers;
        public final int totalEvents;

        public CategoryMetrics(String category, long clubCount, int totalMembers, int totalEvents) {
            this.category = category;
            this.clubCount = clubCount;
            this.totalMembers = totalMembers;
            this.totalEvents = totalEvents;
        }
    }

    /** Converts raw DAO event maps into typed EventSummary objects using Stream.map(). */
    public static List<EventSummary> toEventSummaries(List<Map<String, Object>> rawEvents) {
        if (rawEvents == null) return Collections.emptyList();
        return rawEvents.stream()
            .map(EventSummary::fromMap)
            .collect(Collectors.toList());
    }

    /** Converts raw DAO club maps into typed ClubSummary objects using Stream.map(). */
    public static List<ClubSummary> toClubSummaries(List<Map<String, Object>> rawClubs) {
        if (rawClubs == null) return Collections.emptyList();
        return rawClubs.stream()
            .map(ClubSummary::fromMap)
            .collect(Collectors.toList());
    }

    /**
     * Filters and sorts events in-memory using Java Stream API.
     */
    public static List<EventSummary> filterAndSortEvents(
            List<EventSummary> events, String keyword, boolean onlyAvailableSeats, boolean sortByPopularityDesc) {
        if (events == null) return Collections.emptyList();
        String kw = (keyword == null) ? "" : keyword.trim().toLowerCase();

        Comparator<EventSummary> comparator = sortByPopularityDesc
            ? Comparator.comparingInt(EventSummary::getBookedCount).reversed()
                .thenComparing(EventSummary::getEventDate)
            : Comparator.comparing(EventSummary::getEventDate)
                .thenComparingInt(EventSummary::getId);

        return events.stream()
            .filter(ev -> kw.isEmpty()
                || ev.getTitle().toLowerCase().contains(kw)
                || ev.getClubName().toLowerCase().contains(kw)
                || ev.getCategory().toLowerCase().contains(kw)
                || ev.getVenue().toLowerCase().contains(kw))
            .filter(ev -> !onlyAvailableSeats || ev.hasAvailableSeats())
            .sorted(comparator)
            .collect(Collectors.toList());
    }

    /**
     * Groups clubs by category using Collectors.groupingBy and aggregates members & events.
     */
    public static List<CategoryMetrics> aggregateClubsByCategory(List<ClubSummary> clubs) {
        if (clubs == null || clubs.isEmpty()) return Collections.emptyList();

        Map<String, List<ClubSummary>> grouped = clubs.stream()
            .collect(Collectors.groupingBy(ClubSummary::getCategory, LinkedHashMap::new, Collectors.toList()));

        return grouped.entrySet().stream()
            .map(entry -> {
                List<ClubSummary> group = entry.getValue();
                int members = group.stream().mapToInt(ClubSummary::getMemberCount).sum();
                int events = group.stream().mapToInt(ClubSummary::getEventCount).sum();
                return new CategoryMetrics(entry.getKey(), group.size(), members, events);
            })
            .sorted(Comparator.comparingInt((CategoryMetrics m) -> m.totalMembers).reversed()
                .thenComparing(m -> m.category))
            .collect(Collectors.toList());
    }

    /**
     * Finds high-demand capped events above a minimum occupancy threshold using Stream filter & sort.
     */
    public static List<EventSummary> findHighDemandEvents(List<EventSummary> events, double minOccupancyPct) {
        if (events == null) return Collections.emptyList();
        return events.stream()
            .filter(ev -> ev.getCapacity() > 0)
            .filter(ev -> ev.getOccupancyPercent() >= minOccupancyPct)
            .sorted(Comparator.comparingDouble(EventSummary::getOccupancyPercent)
                .thenComparingInt(EventSummary::getBookedCount)
                .reversed())
            .collect(Collectors.toList());
    }

    /** Computes average occupancy percentage across all capacity-capped events using Streams. */
    public static double averageCappedOccupancy(List<EventSummary> events) {
        if (events == null || events.isEmpty()) return 0.0;
        return events.stream()
            .filter(ev -> ev.getCapacity() > 0)
            .mapToDouble(EventSummary::getOccupancyPercent)
            .average()
            .orElse(0.0);
    }

    /**
     * Concurrently fetches system analytics from MySQL via ExecutorService (3 worker threads)
     * and writes a formatted executive report file.
     */
    public static Path exportExecutiveReportConcurrently(String actorEmail) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            Future<Map<String, Object>> statsFuture = pool.submit(ReportDAO::dashboardStats);
            Future<List<Map<String, Object>>> clubsFuture = pool.submit(() -> ReportDAO.topClubsByMembers(10));
            Future<List<Map<String, Object>>> eventsFuture = pool.submit(() -> ReportDAO.topEventsByBookings(10));

            Map<String, Object> stats = statsFuture.get(15, TimeUnit.SECONDS);
            List<Map<String, Object>> topClubs = clubsFuture.get(15, TimeUnit.SECONDS);
            List<Map<String, Object>> topEvents = eventsFuture.get(15, TimeUnit.SECONDS);

            Path exportDir = Paths.get("exports");
            Files.createDirectories(exportDir);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path outFile = exportDir.resolve("NEXUS_CAMPUS_REPORT_" + stamp + ".txt");

            try (BufferedWriter bw = Files.newBufferedWriter(outFile, StandardCharsets.UTF_8)) {
                bw.write("============================================================================");
                bw.newLine();
                bw.write(" NEXUS CAMPUS — CHITKARA UNIVERSITY EXECUTIVE SYSTEM REPORT");
                bw.newLine();
                bw.write(" Generated On : " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                bw.newLine();
                bw.write(" Generated By : " + actorEmail + " (Concurrent ExecutorService Export)");
                bw.newLine();
                bw.write("============================================================================");
                bw.newLine();
                bw.newLine();

                bw.write("--- 1. SYSTEM DASHBOARD METRICS ---");
                bw.newLine();
                for (Map.Entry<String, Object> entry : stats.entrySet()) {
                    bw.write(String.format("  %-25s : %s", entry.getKey(), entry.getValue()));
                    bw.newLine();
                }
                bw.newLine();

                bw.write("--- 2. TOP CLUBS BY MEMBERSHIP ---");
                bw.newLine();
                for (Map<String, Object> c : topClubs) {
                    bw.write(String.format("  * %-40s [%-4s] : %s members",
                        c.get("name"), c.get("source"), c.get("memberCount")));
                    bw.newLine();
                }
                bw.newLine();

                bw.write("--- 3. TOP EVENTS BY BOOKINGS ---");
                bw.newLine();
                for (Map<String, Object> ev : topEvents) {
                    bw.write(String.format("  * %-45s (%s) : %s passes",
                        ev.get("title"), ev.get("eventDate"), ev.get("bookingCount")));
                    bw.newLine();
                }
                bw.newLine();
                bw.write("============================================================================");
                bw.newLine();
                bw.write(" END OF REPORT");
                bw.newLine();
                bw.write("============================================================================");
                bw.newLine();
            }

            AuditLogger.log("INFO", actorEmail, "EXPORT_EXEC_REPORT", "File=" + outFile.toString());
            return outFile;
        } finally {
            pool.shutdown();
        }
    }
}
