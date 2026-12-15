package com.nexus.model;

import java.util.Map;

/**
 * EventSummary — Typed POJO representing an event record for Stream-based filtering & occupancy analytics.
 */
public class EventSummary {

    private final int id;
    private final String title;
    private final String clubName;
    private final String category;
    private final String eventDate;
    private final String eventTime;
    private final String venue;
    private final int capacity;
    private final int bookedCount;
    private final String status;

    public EventSummary(int id, String title, String clubName, String category,
                        String eventDate, String eventTime, String venue,
                        int capacity, int bookedCount, String status) {
        this.id = id;
        this.title = title;
        this.clubName = clubName;
        this.category = category;
        this.eventDate = eventDate;
        this.eventTime = eventTime;
        this.venue = venue;
        this.capacity = capacity;
        this.bookedCount = bookedCount;
        this.status = status;
    }

    public static EventSummary fromMap(Map<String, Object> m) {
        int id = m.get("id") instanceof Number ? ((Number) m.get("id")).intValue() : 0;
        String title = str(m.get("title"), "-");
        String clubName = m.get("clubName") != null ? String.valueOf(m.get("clubName")) : "Campus-Wide";
        String category = str(m.get("category"), "General");
        String date = str(m.get("eventDate"), "-");
        String time = str(m.get("eventTime"), "-");
        String venue = str(m.get("venue"), "-");
        int cap = m.get("capacity") instanceof Number ? ((Number) m.get("capacity")).intValue() : 0;
        int booked = m.get("bookedCount") instanceof Number ? ((Number) m.get("bookedCount")).intValue() : 0;
        String status = str(m.get("status"), "OPEN");
        return new EventSummary(id, title, clubName, category, date, time, venue, cap, booked, status);
    }

    private static String str(Object o, String def) {
        if (o == null) return def;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? def : s;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getClubName() { return clubName; }
    public String getCategory() { return category; }
    public String getEventDate() { return eventDate; }
    public String getEventTime() { return eventTime; }
    public String getVenue() { return venue; }
    public int getCapacity() { return capacity; }
    public int getBookedCount() { return bookedCount; }
    public String getStatus() { return status; }

    public int getRemainingSeats() {
        return capacity <= 0 ? Integer.MAX_VALUE : Math.max(0, capacity - bookedCount);
    }

    public double getOccupancyPercent() {
        if (capacity <= 0) return 0.0;
        return Math.min(100.0, (bookedCount * 100.0) / capacity);
    }

    public boolean hasAvailableSeats() {
        return capacity == 0 || bookedCount < capacity;
    }
}
