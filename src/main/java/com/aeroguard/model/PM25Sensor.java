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
 * Concrete particulate sensor measuring fine inhalable particles (PM2.5 <= 2.5 micrometers).
 */
public class PM25Sensor extends BaseSensor {

    public static final double MAX_LIMIT = 1000.0;

    public PM25Sensor(int id, int stationId, String sensorCode, String serialNumber,
                      String modelName, String unit, SensorStatus status, int batteryLevel,
                      LocalDate installationDate, LocalDateTime lastCalibratedAt,
                      LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, sensorCode, serialNumber, modelName, SensorType.PARTICULATE,
                PollutantType.PM2_5.name(), unit, status, batteryLevel, installationDate,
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
        return "Laser Light Scattering / Beta Attenuation (Fine Particulate <= 2.5 um)";
    }

    @Override
    public PollutantType getPrimaryPollutant() {
        return PollutantType.PM2_5;
    }

    @Override
    public double simulateConcentration(SimulationScenario scenario, String stationZone) {
        double mult = resolveZoneBias(stationZone) * scenario.getMultiplier();
        double raw = ThreadLocalRandom.current().nextDouble(22.0, 54.0) * mult;
        return Math.round(Math.min(900.0, Math.max(4.0, raw)) * 10.0) / 10.0;
    }
}
