package com.aeroguard.model;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;

import java.util.List;
import java.util.Map;

/**
 * Snapshot aggregate powering the live Dashboard view, strictly populated from real database records.
 */
public final class DashboardSummary {

    public static final class StationHealthRow {
        private final int stationId;
        private final String stationCode;
        private final String stationName;
        private final String zone;
        private final String status;
        private final int latestAqi;
        private final AQICategory category;
        private final PollutantType dominantPollutant;
        private final String weatherSummary;
        private final String lastUpdated;

        public StationHealthRow(int stationId, String stationCode, String stationName, String zone,
                                String status, int latestAqi, AQICategory category,
                                PollutantType dominantPollutant, String weatherSummary, String lastUpdated) {
            this.stationId = stationId;
            this.stationCode = stationCode;
            this.stationName = stationName;
            this.zone = zone;
            this.status = status;
            this.latestAqi = latestAqi;
            this.category = category;
            this.dominantPollutant = dominantPollutant;
            this.weatherSummary = weatherSummary;
            this.lastUpdated = lastUpdated;
        }

        public int getStationId() { return stationId; }
        public String getStationCode() { return stationCode; }
        public String getStationName() { return stationName; }
        public String getZone() { return zone; }
        public String getStatus() { return status; }
        public int getLatestAqi() { return latestAqi; }
        public AQICategory getCategory() { return category; }
        public PollutantType getDominantPollutant() { return dominantPollutant; }
        public String getWeatherSummary() { return weatherSummary; }
        public String getLastUpdated() { return lastUpdated; }
    }

    private final String networkName;
    private final int totalStations;
    private final int onlineStations;
    private final int totalSensors;
    private final int activeSensors;
    private final int totalReadings;
    private final int averageAqi;
    private final AQICategory averageCategory;
    private final int activeAlerts;
    private final int criticalAlerts;
    private final PollutantType dominantPollutant;
    private final List<StationHealthRow> stationHealthRows;
    private final List<Reading> recentReadings;
    private final Map<String, Double> dailyAqiTrend;
    private final Map<PollutantType, Double> averagePollutants;
    private final Map<AQICategory, Integer> aqiDistribution;
    private final Recommendation activeRecommendation;

    public DashboardSummary(String networkName, int totalStations, int onlineStations,
                            int totalSensors, int activeSensors, int totalReadings,
                            int averageAqi, AQICategory averageCategory,
                            int activeAlerts, int criticalAlerts, PollutantType dominantPollutant,
                            List<StationHealthRow> stationHealthRows, List<Reading> recentReadings,
                            Map<String, Double> dailyAqiTrend, Map<PollutantType, Double> averagePollutants,
                            Map<AQICategory, Integer> aqiDistribution, Recommendation activeRecommendation) {
        this.networkName = networkName;
        this.totalStations = totalStations;
        this.onlineStations = onlineStations;
        this.totalSensors = totalSensors;
        this.activeSensors = activeSensors;
        this.totalReadings = totalReadings;
        this.averageAqi = averageAqi;
        this.averageCategory = averageCategory;
        this.activeAlerts = activeAlerts;
        this.criticalAlerts = criticalAlerts;
        this.dominantPollutant = dominantPollutant;
        this.stationHealthRows = stationHealthRows;
        this.recentReadings = recentReadings;
        this.dailyAqiTrend = dailyAqiTrend;
        this.averagePollutants = averagePollutants;
        this.aqiDistribution = aqiDistribution;
        this.activeRecommendation = activeRecommendation;
    }

    public String getNetworkName() { return networkName; }
    public int getTotalStations() { return totalStations; }
    public int getOnlineStations() { return onlineStations; }
    public int getTotalSensors() { return totalSensors; }
    public int getActiveSensors() { return activeSensors; }
    public int getTotalReadings() { return totalReadings; }
    public int getAverageAqi() { return averageAqi; }
    public AQICategory getAverageCategory() { return averageCategory; }
    public int getActiveAlerts() { return activeAlerts; }
    public int getCriticalAlerts() { return criticalAlerts; }
    public PollutantType getDominantPollutant() { return dominantPollutant; }
    public List<StationHealthRow> getStationHealthRows() { return stationHealthRows; }
    public List<Reading> getRecentReadings() { return recentReadings; }
    public Map<String, Double> getDailyAqiTrend() { return dailyAqiTrend; }
    public Map<PollutantType, Double> getAveragePollutants() { return averagePollutants; }
    public Map<AQICategory, Integer> getAqiDistribution() { return aqiDistribution; }
    public Recommendation getActiveRecommendation() { return activeRecommendation; }
}
