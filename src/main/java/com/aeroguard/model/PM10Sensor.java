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
 * Concrete particulate sensor measuring coarse inhalable dust particles (PM10 <= 10 micrometers).
 */
public class PM10Sensor extends BaseSensor {

    public static final double MAX_LIMIT = 1200.0;

    public PM10Sensor(int id, int stationId, String sensorCode, String serialNumber,
                      String modelName, String unit, SensorStatus status, int batteryLevel,
                      LocalDate installationDate, LocalDateTime lastCalibratedAt,
                      LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, sensorCode, serialNumber, modelName, SensorType.PARTICULATE,
                PollutantType.PM10.name(), unit, status, batteryLevel, installationDate,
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
        return "Optical Particle Counter (Coarse Dust & Road Particulate <= 10 um)";
    }

    @Override
    public PollutantType getPrimaryPollutant() {
        return PollutantType.PM10;
    }

    @Override
    public double simulateConcentration(SimulationScenario scenario, String stationZone) {
        double mult = resolveZoneBias(stationZone) * scenario.getMultiplier();
        double raw = ThreadLocalRandom.current().nextDouble(42.0, 98.0) * mult;
        return Math.round(Math.min(1100.0, Math.max(8.0, raw)) * 10.0) / 10.0;
    }
}
