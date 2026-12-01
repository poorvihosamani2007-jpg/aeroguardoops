package com.aeroguard.model;

import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.interfaces.Validatable;

/**
 * Application-wide persistent configuration loaded from and saved to the `app_settings` table.
 */
public class AppSettings implements Validatable {

    public static final String KEY_CITY_NAME = "city_name";
    public static final String KEY_ALERT_THRESHOLD = "alert_aqi_threshold";
    public static final String KEY_HOTSPOT_THRESHOLD = "hotspot_aqi_threshold";
    public static final String KEY_SIM_INTERVAL = "simulation_interval_sec";
    public static final String KEY_AUTO_ALERT_ENABLED = "auto_alert_enabled";

    private String cityName;
    private int alertAqiThreshold;
    private int hotspotAqiThreshold;
    private int simulationIntervalSec;
    private boolean autoAlertEnabled;

    public AppSettings() {
        this("Bengaluru Metropolitan Network", 150, 150, 6, true);
    }

    public AppSettings(String cityName, int alertAqiThreshold, int hotspotAqiThreshold,
                       int simulationIntervalSec, boolean autoAlertEnabled) {
        this.cityName = cityName;
        this.alertAqiThreshold = alertAqiThreshold;
        this.hotspotAqiThreshold = hotspotAqiThreshold;
        this.simulationIntervalSec = simulationIntervalSec;
        this.autoAlertEnabled = autoAlertEnabled;
    }

    @Override
    public void validate() throws ValidationException {
        if (cityName == null || cityName.isBlank() || cityName.length() > 120) {
            throw new ValidationException("Monitoring network / city name is required.");
        }
        if (alertAqiThreshold < 50 || alertAqiThreshold > 450) {
            throw new ValidationException("Alert AQI threshold must be between 50 and 450.");
        }
        if (hotspotAqiThreshold < 50 || hotspotAqiThreshold > 450) {
            throw new ValidationException("Hotspot AQI threshold must be between 50 and 450.");
        }
        if (simulationIntervalSec < 2 || simulationIntervalSec > 60) {
            throw new ValidationException("Simulation interval must be between 2 and 60 seconds.");
        }
    }

    public String getCityName() { return cityName; }
    public void setCityName(String cityName) { this.cityName = cityName; }

    public int getAlertAqiThreshold() { return alertAqiThreshold; }
    public void setAlertAqiThreshold(int alertAqiThreshold) { this.alertAqiThreshold = alertAqiThreshold; }

    public int getHotspotAqiThreshold() { return hotspotAqiThreshold; }
    public void setHotspotAqiThreshold(int hotspotAqiThreshold) { this.hotspotAqiThreshold = hotspotAqiThreshold; }

    public int getSimulationIntervalSec() { return simulationIntervalSec; }
    public void setSimulationIntervalSec(int simulationIntervalSec) { this.simulationIntervalSec = simulationIntervalSec; }

    public boolean isAutoAlertEnabled() { return autoAlertEnabled; }
    public void setAutoAlertEnabled(boolean autoAlertEnabled) { this.autoAlertEnabled = autoAlertEnabled; }
}
