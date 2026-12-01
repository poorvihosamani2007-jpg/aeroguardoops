package com.aeroguard.enums;

/**
 * Operational states for monitoring station sensors.
 */
public enum SensorStatus {
    ONLINE("Online", "#15803D"),
    OFFLINE("Offline", "#64748B"),
    CALIBRATING("Calibrating", "#D97706"),
    FAULTY("Faulty", "#DC2626");

    private final String displayName;
    private final String hexColor;

    SensorStatus(String displayName, String hexColor) {
        this.displayName = displayName;
        this.hexColor = hexColor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getHexColor() {
        return hexColor;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
