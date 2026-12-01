package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;

import java.time.LocalDateTime;

/**
 * Concrete alert generated for hardware sensor health anomalies (faulty hardware, offline unit, or low battery).
 */
public class SensorAlert extends BaseAlert {

    public static final String TYPE_CODE = "SENSOR_HEALTH_ALERT";

    private Integer sensorId;
    private String sensorCode;
    private int batteryLevel;

    public SensorAlert(int stationId, Integer sensorId, String sensorCode, int batteryLevel,
                       AlertSeverity severity, String title, String description) {
        this(0, stationId, sensorId, sensorCode, batteryLevel, severity, AlertStatus.OPEN,
                title, description, LocalDateTime.now(), null, null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now());
    }

    public SensorAlert(int id, int stationId, Integer sensorId, String sensorCode, int batteryLevel,
                       AlertSeverity severity, AlertStatus status, String title, String description,
                       LocalDateTime triggeredAt, String acknowledgedBy, LocalDateTime acknowledgedAt,
                       String resolvedBy, LocalDateTime resolvedAt, String resolutionNotes,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, TYPE_CODE, severity, status, title, description, triggeredAt,
                acknowledgedBy, acknowledgedAt, resolvedBy, resolvedAt, resolutionNotes,
                createdAt, updatedAt);
        this.sensorId = sensorId;
        this.sensorCode = sensorCode;
        this.batteryLevel = batteryLevel;
    }

    @Override
    public String getAlertCategory() {
        return "Sensor Hardware Health";
    }

    @Override
    public String getActionableGuidance() {
        if (batteryLevel <= 25) {
            return "Dispatch field technician to replace/recharge sensor battery pack and run zero-point calibration.";
        }
        return "Inspect physical sensor housing, check power/telemetry link, and recalibrate unit before resuming automated logging.";
    }

    @Override
    public String formatSummary() {
        return String.format("[SENSOR %s] %s — %s (Battery: %d%%)",
                sensorCode != null ? sensorCode : ("#" + sensorId),
                getSeverity().getLabel(), getTitle(), batteryLevel);
    }

    public Integer getSensorId() { return sensorId; }
    public void setSensorId(Integer sensorId) { this.sensorId = sensorId; }

    public String getSensorCode() { return sensorCode; }
    public void setSensorCode(String sensorCode) { this.sensorCode = sensorCode; }

    public int getBatteryLevel() { return batteryLevel; }
    public void setBatteryLevel(int batteryLevel) { this.batteryLevel = batteryLevel; }
}
