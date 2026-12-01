package com.aeroguard.enums;

/**
 * Hardware classification for air-quality sensors.
 */
public enum SensorType {
    PARTICULATE("Particulate Matter Sensor"),
    GAS("Electrochemical Gas Sensor"),
    MULTI_POLLUTANT("Multi-Pollutant Integrated Pod");

    private final String displayName;

    SensorType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
