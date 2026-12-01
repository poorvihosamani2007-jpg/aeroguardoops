package com.aeroguard.enums;

/**
 * Origin of a recorded pollution reading so simulated data is always clearly distinguished.
 */
public enum DataSourceType {
    MANUAL("Manual Entry"),
    SEEDED("Seeded Baseline"),
    SIMULATED("Simulated Telemetry");

    private final String label;

    DataSourceType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
