package com.aeroguard.service;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.dao.AlertDAO;
import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.SensorDAO;
import com.aeroguard.dao.StationDAO;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.model.SensorAlert;

import java.util.List;
import java.util.Optional;

/**
 * Business logic service for hardware Sensors CRUD, calibration, station association,
 * and automatic SensorAlert generation for faulty/low-battery sensors.
 */
public class SensorService {

    private final SensorDAO sensorDAO;
    private final StationDAO stationDAO;
    private final AlertDAO alertDAO;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public SensorService(SensorDAO sensorDAO, StationDAO stationDAO, AlertDAO alertDAO,
                         AuditLogDAO auditLogDAO, AuthService authService) {
        this.sensorDAO = sensorDAO;
        this.stationDAO = stationDAO;
        this.alertDAO = alertDAO;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    public List<BaseSensor> getAllSensors() throws DatabaseOperationException {
        return sensorDAO.findAll();
    }

    public List<BaseSensor> getSensorsByStation(int stationId) throws DatabaseOperationException {
        return sensorDAO.findByStationId(stationId);
    }

    public List<BaseSensor> filterSensors(Integer stationId, SensorStatus status, String search)
            throws DatabaseOperationException {
        return sensorDAO.findFiltered(stationId, status, search);
    }

    public BaseSensor createSensor(BaseSensor sensor) throws AeroGuardException {
        authService.requireWriteAccess();
        sensor.validate();
        if (stationDAO.findById(sensor.getStationId()).isEmpty()) {
            throw new ValidationException("Assigned monitoring station #" + sensor.getStationId() + " does not exist.");
        }
        try {
            BaseSensor saved = sensorDAO.save(sensor);
            evaluateSensorHealthAlert(saved);
            auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                    "CREATE_SENSOR", "SENSOR", String.valueOf(saved.getId()),
                    "Registered " + saved.getClass().getSimpleName() + " " + saved.getSensorCode());
            return sensorDAO.findById(saved.getId()).orElse(saved);
        } catch (DatabaseOperationException e) {
            if (e.isDuplicateKeyError()) {
                throw new ValidationException("A sensor with the same sensor code or serial number already exists.");
            }
            throw e;
        }
    }

    public BaseSensor updateSensor(BaseSensor sensor) throws AeroGuardException {
        authService.requireWriteAccess();
        if (sensor.getId() <= 0) {
            throw new ValidationException("Valid sensor ID is required for update.");
        }
        sensor.validate();
        if (stationDAO.findById(sensor.getStationId()).isEmpty()) {
            throw new ValidationException("Assigned monitoring station #" + sensor.getStationId() + " does not exist.");
        }
        try {
            boolean updated = sensorDAO.update(sensor);
            if (!updated) {
                throw new ValidationException("Sensor #" + sensor.getId() + " was not found.");
            }
            evaluateSensorHealthAlert(sensor);
            auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                    "UPDATE_SENSOR", "SENSOR", String.valueOf(sensor.getId()),
                    "Updated sensor " + sensor.getSensorCode() + " (status=" + sensor.getStatus()
                            + ", battery=" + sensor.getBatteryLevel() + "%)");
            return sensorDAO.findById(sensor.getId()).orElse(sensor);
        } catch (DatabaseOperationException e) {
            if (e.isDuplicateKeyError()) {
                throw new ValidationException("Another sensor already uses that sensor code or serial number.");
            }
            throw e;
        }
    }

    public BaseSensor calibrateSensor(int sensorId) throws AeroGuardException {
        authService.requireWriteAccess();
        Optional<BaseSensor> opt = sensorDAO.findById(sensorId);
        if (opt.isEmpty()) {
            throw new ValidationException("Sensor #" + sensorId + " not found.");
        }
        sensorDAO.markCalibrated(sensorId);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "CALIBRATE_SENSOR", "SENSOR", String.valueOf(sensorId),
                "Calibrated sensor " + opt.get().getSensorCode() + " and restored status to ONLINE.");
        return sensorDAO.findById(sensorId).orElse(opt.get());
    }

    public void deleteSensor(int sensorId) throws AeroGuardException {
        authService.requireWriteAccess();
        Optional<BaseSensor> opt = sensorDAO.findById(sensorId);
        if (opt.isEmpty()) {
            throw new ValidationException("Sensor #" + sensorId + " not found.");
        }
        sensorDAO.deleteById(sensorId);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "DELETE_SENSOR", "SENSOR", String.valueOf(sensorId),
                "Deleted sensor " + opt.get().getSensorCode());
    }

    /**
     * Generates a SensorAlert polymorphically when a sensor enters FAULTY state or drops below 25% battery,
     * while preventing duplicate open alerts for the same sensor.
     */
    private void evaluateSensorHealthAlert(BaseSensor sensor) throws DatabaseOperationException {
        if (!sensor.needsMaintenanceAttention()) {
            return;
        }
        if (!alertDAO.supportsStandaloneSensorAlerts()) {
            return;
        }
        if (alertDAO.existsOpenSensorAlert(sensor.getId())) {
            return;
        }
        AlertSeverity severity = (sensor.getStatus() == SensorStatus.FAULTY || sensor.getBatteryLevel() <= 10)
                ? AlertSeverity.VERY_POOR : AlertSeverity.MODERATE;
        String title = "Sensor Maintenance Alert — " + sensor.getSensorCode();
        String desc = String.format("Sensor %s (%s) reported %s (battery %d%%). %s",
                sensor.getSensorCode(), sensor.getModelName(), sensor.getStatus().getDisplayName(),
                sensor.getBatteryLevel(), sensor.getHealthSummary());
        SensorAlert alert = new SensorAlert(sensor.getStationId(), sensor.getId(), sensor.getSensorCode(),
                sensor.getBatteryLevel(), severity, title, desc);
        alertDAO.save(alert);
    }
}
