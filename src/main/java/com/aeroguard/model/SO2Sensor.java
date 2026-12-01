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
 * Concrete electrochemical gas sensor measuring Sulfur Dioxide (SO2) from industrial fuel emissions.
 */
public class SO2Sensor extends BaseSensor {

    public static final double MAX_LIMIT = 3000.0;

    public SO2Sensor(int id, int stationId, String sensorCode, String serialNumber,
                     String modelName, String unit, SensorStatus status, int batteryLevel,
                     LocalDate installationDate, LocalDateTime lastCalibratedAt,
                     LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, sensorCode, serialNumber, modelName, SensorType.GAS,
                PollutantType.SO2.name(), unit, status, batteryLevel, installationDate,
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
        return "UV Fluorescence / Electrochemical Cell (Sulfur Dioxide)";
    }

    @Override
    public PollutantType getPrimaryPollutant() {
        return PollutantType.SO2;
    }

    @Override
    public double simulateConcentration(SimulationScenario scenario, String stationZone) {
        double mult = resolveZoneBias(stationZone) * scenario.getMultiplier();
        double raw = ThreadLocalRandom.current().nextDouble(10.0, 42.0) * mult;
        return Math.round(Math.min(2400.0, Math.max(3.0, raw)) * 10.0) / 10.0;
    }
}
