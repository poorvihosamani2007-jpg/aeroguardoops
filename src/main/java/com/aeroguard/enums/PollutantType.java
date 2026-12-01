package com.aeroguard.enums;

/**
 * Six criteria pollutants monitored by AeroGuard with measurement units and upper validation bounds.
 */
public enum PollutantType {
    PM2_5("PM2.5", "ug/m3", 1000.0),
    PM10("PM10", "ug/m3", 1200.0),
    NO2("NO2", "ug/m3", 1000.0),
    SO2("SO2", "ug/m3", 3000.0),
    CO("CO", "mg/m3", 100.0),
    O3("O3", "ug/m3", 1500.0);

    private final String displayName;
    private final String unit;
    private final double maxValidConcentration;

    PollutantType(String displayName, String unit, double maxValidConcentration) {
        this.displayName = displayName;
        this.unit = unit;
        this.maxValidConcentration = maxValidConcentration;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getUnit() {
        return unit;
    }

    public double getMaxValidConcentration() {
        return maxValidConcentration;
    }

    @Override
    public String toString() {
        return displayName + " (" + unit + ")";
    }
}
