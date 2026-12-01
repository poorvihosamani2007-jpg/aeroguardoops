package com.aeroguard.enums;

/**
 * Incident lifecycle status for alerts.
 */
public enum AlertStatus {
    OPEN("Open", "#DC2626"),
    ACKNOWLEDGED("Acknowledged", "#D97706"),
    RESOLVED("Resolved", "#15803D");

    private final String label;
    private final String hexColor;

    AlertStatus(String label, String hexColor) {
        this.label = label;
        this.hexColor = hexColor;
    }

    public String getLabel() {
        return label;
    }

    public String getHexColor() {
        return hexColor;
    }

    @Override
    public String toString() {
        return label;
    }
}
