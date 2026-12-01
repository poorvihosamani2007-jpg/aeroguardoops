package com.aeroguard.enums;

/**
 * Indian National Air Quality Index (CPCB) categories with AQI bounds, display labels, and UI color tokens.
 */
public enum AQICategory {
    GOOD(0, 50, "Good", "#15803D", "Minimal impact"),
    SATISFACTORY(51, 100, "Satisfactory", "#65A30D", "Minor breathing discomfort to sensitive people"),
    MODERATE(101, 200, "Moderate", "#D97706", "Breathing discomfort to people with lung, asthma and heart diseases"),
    POOR(201, 300, "Poor", "#EA580C", "Breathing discomfort to most people on prolonged exposure"),
    VERY_POOR(301, 400, "Very Poor", "#DC2626", "Respiratory illness on prolonged exposure"),
    SEVERE(401, 500, "Severe", "#7F1D1D", "Affects healthy people and seriously impacts those with existing diseases");

    private final int minAqi;
    private final int maxAqi;
    private final String label;
    private final String hexColor;
    private final String healthImpact;

    AQICategory(int minAqi, int maxAqi, String label, String hexColor, String healthImpact) {
        this.minAqi = minAqi;
        this.maxAqi = maxAqi;
        this.label = label;
        this.hexColor = hexColor;
        this.healthImpact = healthImpact;
    }

    public int getMinAqi() {
        return minAqi;
    }

    public int getMaxAqi() {
        return maxAqi;
    }

    public String getLabel() {
        return label;
    }

    public String getHexColor() {
        return hexColor;
    }

    public String getHealthImpact() {
        return healthImpact;
    }

    public static AQICategory fromAqi(int aqi) {
        if (aqi <= 50) return GOOD;
        if (aqi <= 100) return SATISFACTORY;
        if (aqi <= 200) return MODERATE;
        if (aqi <= 300) return POOR;
        if (aqi <= 400) return VERY_POOR;
        return SEVERE;
    }

    @Override
    public String toString() {
        return label;
    }
}
