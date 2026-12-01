package com.aeroguard.enums;

/**
 * Sensor simulation profiles controlling generated pollutant multipliers.
 */
public enum SimulationScenario {
    NORMAL("Normal Urban Baseline", 1.0, "Typical Bengaluru daytime ambient dispersion."),
    RUSH_HOUR("Peak Traffic Rush Hour", 1.9, "Elevated PM2.5, PM10, NO2, and CO along arterial corridors."),
    POLLUTION_EVENT("Severe Pollution Event", 3.2, "Acute industrial/smog episode triggering high-severity alerts.");

    private final String displayName;
    private final double multiplier;
    private final String description;

    SimulationScenario(String displayName, double multiplier, String description) {
        this.displayName = displayName;
        this.multiplier = multiplier;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getMultiplier() {
        return multiplier;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
