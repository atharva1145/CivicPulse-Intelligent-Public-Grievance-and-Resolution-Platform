package com.civicpulse.model;

public enum ComplaintCategory {
    POTHOLE("Pothole & Road Damage", "PWD_ROADS", 48),
    WATER_LEAKAGE("Water Leakage & Supply", "WATER_BOARD", 24),
    GARBAGE("Garbage Accumulation", "SANITATION", 18),
    STREETLIGHT("Broken Streetlight", "STREET_LIGHTING", 36),
    DRAINAGE("Waterlogging & Drainage", "SEWERAGE_DRAINAGE", 24),
    TRAFFIC_SIGNAL("Traffic Signal Fault", "TRAFFIC_ENG", 12),
    PARK_MAINTENANCE("Park & Public Space", "PARKS_HORTICULTURE", 72),
    ILLEGAL_DUMPING("Illegal Dumping & Debris", "SANITATION", 36);

    private final String displayName;
    private final String defaultDepartmentCode;
    private final int defaultSlaHours;

    ComplaintCategory(String displayName, String defaultDepartmentCode, int defaultSlaHours) {
        this.displayName = displayName;
        this.defaultDepartmentCode = defaultDepartmentCode;
        this.defaultSlaHours = defaultSlaHours;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDefaultDepartmentCode() {
        return defaultDepartmentCode;
    }

    public int getDefaultSlaHours() {
        return defaultSlaHours;
    }
}
