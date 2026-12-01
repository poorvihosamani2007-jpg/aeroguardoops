package com.aeroguard.service;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.dao.AlertDAO;
import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.exceptions.ValidationException;

import java.util.List;

/**
 * Manages pollution and sensor alert lifecycle: filtering, acknowledging, resolving with notes, and deleting.
 */
public class AlertService {

    private final AlertDAO alertDAO;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public AlertService(AlertDAO alertDAO, AuditLogDAO auditLogDAO, AuthService authService) {
        this.alertDAO = alertDAO;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    public List<BaseAlert> getAllAlerts() throws DatabaseOperationException {
        return alertDAO.findAll();
    }

    public List<BaseAlert> filterAlerts(AlertStatus status, AlertSeverity severity, Integer stationId)
            throws DatabaseOperationException {
        return alertDAO.findFiltered(status, severity, stationId);
    }

    public List<BaseAlert> getActiveAlerts() throws DatabaseOperationException {
        List<BaseAlert> all = alertDAO.findAll();
        return all.stream().filter(a -> a.getStatus() != AlertStatus.RESOLVED).toList();
    }

    public void acknowledgeAlert(int alertId) throws AeroGuardException {
        authService.requireWriteAccess();
        boolean updated = alertDAO.acknowledge(alertId, authService.getActorFullName());
        if (!updated) {
            throw new ValidationException("Alert #" + alertId + " is not OPEN or does not exist.");
        }
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "ACKNOWLEDGE_ALERT", "ALERT", String.valueOf(alertId),
                "Acknowledged alert #" + alertId);
    }

    public void resolveAlert(int alertId, String resolutionNotes) throws AeroGuardException {
        authService.requireWriteAccess();
        if (resolutionNotes == null || resolutionNotes.isBlank()) {
            throw new ValidationException("Resolution notes are required to resolve an alert.");
        }
        boolean updated = alertDAO.resolve(alertId, authService.getActorFullName(), resolutionNotes.trim());
        if (!updated) {
            throw new ValidationException("Alert #" + alertId + " is already resolved or does not exist.");
        }
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "RESOLVE_ALERT", "ALERT", String.valueOf(alertId),
                "Resolved alert #" + alertId + ": " + resolutionNotes.trim());
    }

    public void deleteAlert(int alertId) throws AeroGuardException {
        authService.requireWriteAccess();
        if (!alertDAO.deleteById(alertId)) {
            throw new ValidationException("Alert #" + alertId + " was not found.");
        }
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "DELETE_ALERT", "ALERT", String.valueOf(alertId),
                "Deleted alert #" + alertId);
    }
}
