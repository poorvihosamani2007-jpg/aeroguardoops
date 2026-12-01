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
 * Concrete gas sensor measuring Carbon Monoxide (CO) in mg/m3.
 */
public class COSensor extends BaseSensor {

    public static final double MAX_LIMIT = 100.0;

    public COSensor(int id, int stationId, String sensorCode, String serialNumber,
                    String modelName, String unit, SensorStatus status, int batteryLevel,
                    LocalDate installationDate, LocalDateTime lastCalibratedAt,
                    LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, sensorCode, serialNumber, modelName, SensorType.GAS,
                PollutantType.CO.name(), unit, status, batteryLevel, installationDate,
                lastCalibratedAt, lastReadingAt, createdAt, updatedAt);
    }

    @Override
    public double getMaxPhysicalLimit() {
        return MAX_LIMIT;
    }

    @Override
    public String getDefaultUnit() {
        return "mg/m3";
    }

    @Override
    public String getSensingPrinciple() {
        return "Non-Dispersive Infrared / Electrochemical Fuel Cell (Carbon Monoxide)";
    }

    @Override
    public PollutantType getPrimaryPollutant() {
        return PollutantType.CO;
    }

    @Override
    public double simulateConcentration(SimulationScenario scenario, String stationZone) {
        double mult = resolveZoneBias(stationZone) * scenario.getMultiplier();
        double raw = ThreadLocalRandom.current().nextDouble(0.6, 2.3) * mult;
        return Math.round(Math.min(50.0, Math.max(0.2, raw)) * 100.0) / 100.0;
    }
}
