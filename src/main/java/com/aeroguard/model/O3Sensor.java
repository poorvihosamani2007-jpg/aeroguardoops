package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.enums.SimulationScenario;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Concrete gas sensor measuring ground-level Ozone (O3).
 */
public class O3Sensor extends BaseSensor {

    public static final double MAX_LIMIT = 1500.0;

    public O3Sensor(int id, int stationId, String sensorCode, String serialNumber,
                    String modelName, String unit, SensorStatus status, int batteryLevel,
                    LocalDate installationDate, LocalDateTime lastCalibratedAt,
                    LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, sensorCode, serialNumber, modelName, SensorType.GAS,
                PollutantType.O3.name(), unit, status, batteryLevel, installationDate,
                lastCalibratedAt, lastReadingAt, createdAt, updatedAt);
    }

    @Override
    public double getMaxPhysicalLimit() {
        return MAX_LIMIT;
    }

    @Override
    public String getDefaultUnit() {
        return "ug/m3";
    }

    @Override
    public String getSensingPrinciple() {
        return "UV Photometry / Gas-Sensitive Semiconductor (Tropospheric Ozone)";
    }

    @Override
    public PollutantType getPrimaryPollutant() {
        return PollutantType.O3;
    }

    @Override
    public double simulateConcentration(SimulationScenario scenario, String stationZone) {
        double mult = resolveZoneBias(stationZone) * scenario.getMultiplier();
        double raw = ThreadLocalRandom.current().nextDouble(24.0, 68.0) * mult;
        return Math.round(Math.min(1000.0, Math.max(8.0, raw)) * 10.0) / 10.0;
    }
}
