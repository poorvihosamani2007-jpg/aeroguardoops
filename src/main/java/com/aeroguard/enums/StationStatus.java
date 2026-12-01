package com.aeroguard.enums;

/**
 * Operational states for air quality monitoring stations.
 */
public enum StationStatus {
    ONLINE("Online", "#15803D"),
    MAINTENANCE("Maintenance", "#D97706"),
    OFFLINE("Offline", "#DC2626");

    private final String displayName;
    private final String hexColor;

    StationStatus(String displayName, String hexColor) {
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
