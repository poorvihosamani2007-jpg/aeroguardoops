package com.aeroguard.service;

import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.SettingsDAO;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.AppSettings;

/**
 * Manages loading, validating, and persisting AppSettings in the `app_settings` table.
 */
public class SettingsService {

    private final SettingsDAO settingsDAO;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public SettingsService(SettingsDAO settingsDAO, AuditLogDAO auditLogDAO, AuthService authService) {
        this.settingsDAO = settingsDAO;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    public AppSettings getSettings() throws DatabaseOperationException {
        return settingsDAO.loadSettings();
    }

    public AppSettings updateSettings(AppSettings updated) throws AeroGuardException {
        authService.requireAdmin();
        updated.validate();
        settingsDAO.saveSettings(updated);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "UPDATE_SETTINGS", "SETTINGS", "global",
                String.format("Updated settings: city=%s, alertThreshold=%d, hotspotThreshold=%d, simInterval=%ds, autoAlert=%s",
                        updated.getCityName(), updated.getAlertAqiThreshold(), updated.getHotspotAqiThreshold(),
                        updated.getSimulationIntervalSec(), updated.isAutoAlertEnabled()));
        return updated;
    }
}
