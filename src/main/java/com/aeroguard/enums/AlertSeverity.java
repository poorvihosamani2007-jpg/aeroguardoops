package com.aeroguard.enums;

/**
 * Severity tiers for pollution and sensor health alerts.
 */
public enum AlertSeverity {
    MODERATE("Moderate", "#D97706", 1),
    POOR("Poor", "#EA580C", 2),
    VERY_POOR("Very Poor", "#DC2626", 3),
    SEVERE("Severe", "#7F1D1D", 4);

    private final String label;
    private final String hexColor;
    private final int priorityRank;

    AlertSeverity(String label, String hexColor, int priorityRank) {
        this.label = label;
        this.hexColor = hexColor;
        this.priorityRank = priorityRank;
    }

    public String getLabel() {
        return label;
    }

    public String getHexColor() {
        return hexColor;
    }

    public int getPriorityRank() {
        return priorityRank;
    }

    public static AlertSeverity fromAqi(int aqi, int threshold) {
        if (aqi < threshold) {
            return null;
        }
        if (aqi >= 401) return SEVERE;
        if (aqi >= 301) return VERY_POOR;
        if (aqi >= 201) return POOR;
        return MODERATE;
    }

    @Override
    public String toString() {
        return label;
    }
}
