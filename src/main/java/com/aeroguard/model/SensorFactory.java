package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Factory class constructing concrete BaseSensor subclasses polymorphically
 * from database rows or GUI form inputs.
 */
public final class SensorFactory {

    private SensorFactory() {
    }

    public static BaseSensor create(int id, int stationId, String sensorCode, String serialNumber,
                                    String modelName, SensorType sensorType, String measuredPollutantCode,
                                    String unit, SensorStatus status, int batteryLevel,
                                    LocalDate installationDate, LocalDateTime lastCalibratedAt,
                                    LocalDateTime lastReadingAt, LocalDateTime createdAt,
                                    LocalDateTime updatedAt) {
        String code = measuredPollutantCode == null ? "PM2_5" : measuredPollutantCode.trim().toUpperCase();
        if (sensorType == SensorType.MULTI_POLLUTANT || "ALL".equals(code)) {
            return new MultiPollutantSensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
        }
        return switch (code) {
            case "PM10" -> new PM10Sensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
            case "NO2" -> new NO2Sensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
            case "SO2" -> new SO2Sensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
            case "CO" -> new COSensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
            case "O3" -> new O3Sensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
            default -> new PM25Sensor(id, stationId, sensorCode, serialNumber, modelName,
                    unit, status, batteryLevel, installationDate, lastCalibratedAt, lastReadingAt,
                    createdAt, updatedAt);
        };
    }

    /** Convenience overload creating a blank concrete sensor subclass from type and pollutant code. */
    public static BaseSensor createSensor(SensorType sensorType, String measuredPollutantCode) {
        return create(0, 0, "", "", "", sensorType, measuredPollutantCode,
                "", SensorStatus.ONLINE, 100, LocalDate.now(), null, null,
                LocalDateTime.now(), LocalDateTime.now());
    }

    /** Convenience overload creating a virtual sensor instance for simulation of any single pollutant. */
    public static BaseSensor createVirtual(int stationId, PollutantType pollutant) {
        SensorType type = (pollutant == PollutantType.PM2_5 || pollutant == PollutantType.PM10)
                ? SensorType.PARTICULATE : SensorType.GAS;
        return create(0, stationId, "SIM-" + pollutant.name(), "VIRTUAL-" + pollutant.name(),
                "Virtual " + pollutant.getDisplayName() + " Probe", type, pollutant.name(),
                pollutant.getUnit(), SensorStatus.ONLINE, 100, LocalDate.now(), null, null,
                LocalDateTime.now(), LocalDateTime.now());
    }
}
