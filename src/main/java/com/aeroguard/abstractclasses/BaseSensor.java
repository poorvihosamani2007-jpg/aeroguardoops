package com.aeroguard.abstractclasses;

import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.enums.SimulationScenario;
import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.interfaces.Simulatable;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Abstract base class representing a hardware air-quality sensor deployed at a monitoring station.
 * Concrete subclasses (PM25Sensor, PM10Sensor, NO2Sensor, SO2Sensor, COSensor, O3Sensor, MultiPollutantSensor)
 * override physical range limits, calibration tolerances, and scenario-aware concentration simulation.
 */
public abstract class BaseSensor extends BaseEntity implements Simulatable {

    public static final int LOW_BATTERY_THRESHOLD = 25;

    private int stationId;
    private String stationName;
    private String sensorCode;
    private String serialNumber;
    private String modelName;
    private SensorType sensorType;
    private String measuredPollutantCode; // PM2_5, PM10, NO2, SO2, CO, O3, or ALL
    private String unit;
    private SensorStatus status;
    private int batteryLevel;
    private LocalDate installationDate;
    private LocalDateTime lastCalibratedAt;
    private LocalDateTime lastReadingAt;

    protected BaseSensor() {
        super();
        this.status = SensorStatus.ONLINE;
        this.batteryLevel = 100;
        this.installationDate = LocalDate.now();
    }

    protected BaseSensor(int id, int stationId, String sensorCode, String serialNumber,
                         String modelName, SensorType sensorType, String measuredPollutantCode,
                         String unit, SensorStatus status, int batteryLevel,
                         LocalDate installationDate, LocalDateTime lastCalibratedAt,
                         LocalDateTime lastReadingAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt, updatedAt);
        this.stationId = stationId;
        this.sensorCode = sensorCode;
        this.serialNumber = serialNumber;
        this.modelName = modelName;
        this.sensorType = sensorType;
        this.measuredPollutantCode = measuredPollutantCode;
        this.unit = (unit == null || unit.isBlank()) ? getDefaultUnit() : unit;
        this.status = status != null ? status : SensorStatus.ONLINE;
        this.batteryLevel = Math.max(0, Math.min(100, batteryLevel));
        this.installationDate = installationDate != null ? installationDate : LocalDate.now();
        this.lastCalibratedAt = lastCalibratedAt;
        this.lastReadingAt = lastReadingAt;
    }

    /** Upper physical reading range supported by this hardware sensor class. */
    public abstract double getMaxPhysicalLimit();

    /** Standard measurement unit for this sensor class (e.g., ug/m3 or mg/m3). */
    public abstract String getDefaultUnit();

    /** Hardware sensing technology / principle description for inspection views. */
    public abstract String getSensingPrinciple();

    /** Primary pollutant measured, or null for multi-pollutant pods covering all 6 pollutants. */
    public abstract PollutantType getPrimaryPollutant();

    /** Validates whether an observed concentration falls within this sensor's physical hardware capability. */
    public boolean isWithinPhysicalRange(double value) {
        return Double.isFinite(value) && value >= 0.0 && value <= getMaxPhysicalLimit();
    }

    /** Computes zone dispersion multiplier shared by all concrete sensor subclasses. */
    protected final double resolveZoneBias(String stationZone) {
        if (stationZone == null) return 1.0;
        String z = stationZone.toLowerCase();
        if (z.contains("green") || z.contains("park") || z.contains("eco")) return 0.58;
        if (z.contains("residential")) return 0.78;
        if (z.contains("industrial")) return 1.15;
        if (z.contains("traffic") || z.contains("transit") || z.contains("junction")) return 1.08;
        return 1.0;
    }

    /** Performs calibration, restoring status to ONLINE and updating calibration timestamp. */
    public void calibrate() {
        this.lastCalibratedAt = LocalDateTime.now();
        this.status = SensorStatus.ONLINE;
    }

    public boolean needsMaintenanceAttention() {
        return status == SensorStatus.FAULTY
                || status == SensorStatus.OFFLINE
                || batteryLevel <= LOW_BATTERY_THRESHOLD;
    }

    public String getHealthSummary() {
        if (status == SensorStatus.FAULTY) return "CRITICAL — Hardware Fault";
        if (status == SensorStatus.OFFLINE) return "WARNING — Offline";
        if (batteryLevel <= LOW_BATTERY_THRESHOLD) return "WARNING — Low Battery (" + batteryLevel + "%)";
        if (status == SensorStatus.CALIBRATING) return "INFO — Calibration Active";
        return "HEALTHY (" + batteryLevel + "% battery)";
    }

    @Override
    public void validate() throws ValidationException {
        if (stationId <= 0) {
            throw new ValidationException("Sensor must be assigned to a valid monitoring station.");
        }
        if (sensorCode == null || sensorCode.isBlank() || sensorCode.length() > 40) {
            throw new ValidationException("Sensor code is required (max 40 characters).");
        }
        if (serialNumber == null || serialNumber.isBlank() || serialNumber.length() > 64) {
            throw new ValidationException("Sensor serial number is required (max 64 characters).");
        }
        if (modelName == null || modelName.isBlank() || modelName.length() > 120) {
            throw new ValidationException("Sensor model name is required (max 120 characters).");
        }
        if (sensorType == null) {
            throw new ValidationException("Sensor hardware type is required.");
        }
        if (measuredPollutantCode == null || measuredPollutantCode.isBlank()) {
            throw new ValidationException("Measured pollutant is required.");
        }
        if (batteryLevel < 0 || batteryLevel > 100) {
            throw new ValidationException("Sensor battery level must be between 0% and 100%.");
        }
        if (installationDate == null) {
            throw new ValidationException("Sensor installation date is required.");
        }
    }

    public int getStationId() { return stationId; }
    public void setStationId(int stationId) { this.stationId = stationId; }

    public String getStationName() { return stationName; }
    public void setStationName(String stationName) { this.stationName = stationName; }

    public String getSensorCode() { return sensorCode; }
    public void setSensorCode(String sensorCode) { this.sensorCode = sensorCode; }

    public String getSerialNumber() { return serialNumber; }
    public void setSerialNumber(String serialNumber) { this.serialNumber = serialNumber; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public SensorType getSensorType() { return sensorType; }
    public void setSensorType(SensorType sensorType) { this.sensorType = sensorType; }

    public String getMeasuredPollutantCode() { return measuredPollutantCode; }
    public void setMeasuredPollutantCode(String measuredPollutantCode) { this.measuredPollutantCode = measuredPollutantCode; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public SensorStatus getStatus() { return status; }
    public void setStatus(SensorStatus status) { this.status = status; }

    public int getBatteryLevel() { return batteryLevel; }
    public void setBatteryLevel(int batteryLevel) { this.batteryLevel = batteryLevel; }

    public LocalDate getInstallationDate() { return installationDate; }
    public void setInstallationDate(LocalDate installationDate) { this.installationDate = installationDate; }

    public LocalDateTime getLastCalibratedAt() { return lastCalibratedAt; }
    public void setLastCalibratedAt(LocalDateTime lastCalibratedAt) { this.lastCalibratedAt = lastCalibratedAt; }

    public LocalDateTime getLastReadingAt() { return lastReadingAt; }
    public void setLastReadingAt(LocalDateTime lastReadingAt) { this.lastReadingAt = lastReadingAt; }

    @Override
    public String toString() {
        return sensorCode + " — " + modelName + " [" + measuredPollutantCode + "]";
    }
}
