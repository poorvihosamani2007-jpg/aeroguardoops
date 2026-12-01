package com.aeroguard.dao;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.AppSettings;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * JDBC DAO for `app_settings` key-value persistent configuration.
 */
public class SettingsDAO {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    public Map<String, String> findAllAsMap() throws DatabaseOperationException {
        String sql = "SELECT setting_key, setting_value FROM app_settings";
        Map<String, String> map = new HashMap<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("setting_key"), rs.getString("setting_value"));
            }
            return map;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to load application settings: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public AppSettings loadSettings() throws DatabaseOperationException {
        Map<String, String> map = findAllAsMap();
        String city = map.getOrDefault(AppSettings.KEY_CITY_NAME, "Bengaluru Metropolitan Network");
        int alertThr = parseIntOrDefault(map.get(AppSettings.KEY_ALERT_THRESHOLD), 150);
        int hotspotThr = parseIntOrDefault(map.get(AppSettings.KEY_HOTSPOT_THRESHOLD), 150);
        int simInt = parseIntOrDefault(map.get(AppSettings.KEY_SIM_INTERVAL), 6);
        boolean autoAlert = Boolean.parseBoolean(map.getOrDefault(AppSettings.KEY_AUTO_ALERT_ENABLED, "true"));
        return new AppSettings(city, alertThr, hotspotThr, simInt, autoAlert);
    }

    public void saveSettings(AppSettings settings) throws DatabaseOperationException {
        String sql = "INSERT INTO app_settings (setting_key, setting_value) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            upsert(ps, AppSettings.KEY_CITY_NAME, settings.getCityName());
            upsert(ps, AppSettings.KEY_ALERT_THRESHOLD, String.valueOf(settings.getAlertAqiThreshold()));
            upsert(ps, AppSettings.KEY_HOTSPOT_THRESHOLD, String.valueOf(settings.getHotspotAqiThreshold()));
            upsert(ps, AppSettings.KEY_SIM_INTERVAL, String.valueOf(settings.getSimulationIntervalSec()));
            upsert(ps, AppSettings.KEY_AUTO_ALERT_ENABLED, String.valueOf(settings.isAutoAlertEnabled()));
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to persist application settings: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    private void upsert(PreparedStatement ps, String key, String value) throws SQLException {
        ps.setString(1, key);
        ps.setString(2, value);
        ps.executeUpdate();
    }

    private int parseIntOrDefault(String raw, int fallback) {
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
