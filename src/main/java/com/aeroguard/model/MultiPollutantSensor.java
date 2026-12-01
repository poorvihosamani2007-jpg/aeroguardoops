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
 * Concrete integrated multi-pollutant monitoring pod measuring all six criteria pollutants simultaneously.
 */
public class MultiPollutantSensor extends BaseSensor {

    public static final double MAX_LIMIT = 3000.0;

    public MultiPollutantSensor(int id, int stationId, String sensorCode, String serialNumber,
                                String modelName, String unit, SensorStatus status, int batteryLevel,
                                LocalDate installationDate, LocalDateTime lastCalibratedAt,
                                LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, sensorCode, serialNumber, modelName, SensorType.MULTI_POLLUTANT,
                "ALL", unit, status, batteryLevel, installationDate,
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
        return "Integrated Laser PM + Multi-Channel Electrochemical Gas Pod (All 6 Pollutants)";
    }

    @Override
    public PollutantType getPrimaryPollutant() {
        return null; // Covers all 6 pollutants
    }

    @Override
    public double simulateConcentration(SimulationScenario scenario, String stationZone) {
        // Default composite PM2.5 benchmark when invoked directly via BaseSensor polymorphism
        double mult = resolveZoneBias(stationZone) * scenario.getMultiplier();
        double raw = ThreadLocalRandom.current().nextDouble(22.0, 54.0) * mult;
        return Math.round(Math.min(900.0, Math.max(4.0, raw)) * 10.0) / 10.0;
    }
}
