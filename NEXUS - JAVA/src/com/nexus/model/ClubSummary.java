package com.nexus.model;

import java.util.Map;

/**
 * ClubSummary — Typed POJO representing a club record for Collections and Stream reporting.
 */
public class ClubSummary {

    private final int id;
    private final String name;
    private final String category;
    private final String source;
    private final String coordinatorName;
    private final String headInfo;
    private final int memberCount;
    private final int eventCount;

    public ClubSummary(int id, String name, String category, String source,
                       String coordinatorName, int memberCount, int eventCount) {
        this(id, name, category, source, coordinatorName, "", memberCount, eventCount);
    }

    public ClubSummary(int id, String name, String category, String source,
                       String coordinatorName, String headInfo, int memberCount, int eventCount) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.source = source;
        this.coordinatorName = coordinatorName;
        this.headInfo = headInfo;
        this.memberCount = memberCount;
        this.eventCount = eventCount;
    }

    public static ClubSummary fromMap(Map<String, Object> m) {
        int id = m.get("id") instanceof Number ? ((Number) m.get("id")).intValue() : 0;
        String name = str(m.get("name"), "-");
        String category = str(m.get("category"), "General");
        String source = str(m.get("source"), "OSA");
        String head = m.get("headName") != null
            ? String.valueOf(m.get("headName"))
            : (m.get("coordinatorName") != null ? String.valueOf(m.get("coordinatorName")) : "Unassigned");
        String headInfo = str(m.get("headInfo"), "");
        int members = m.get("memberCount") instanceof Number ? ((Number) m.get("memberCount")).intValue() : 0;
        int events = m.get("eventCount") instanceof Number ? ((Number) m.get("eventCount")).intValue() : 0;
        return new ClubSummary(id, name, category, source, head, headInfo, members, events);
    }

    private static String str(Object o, String def) {
        if (o == null) return def;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? def : s;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getSource() { return source; }
    public String getCoordinatorName() { return coordinatorName; }
    public String getHeadInfo() { return headInfo; }
    public int getMemberCount() { return memberCount; }
    public int getEventCount() { return eventCount; }
}
