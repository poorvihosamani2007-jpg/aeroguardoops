package com.aeroguard.service;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.model.AppSettings;
import com.aeroguard.model.DashboardSummary;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Recommendation;
import com.aeroguard.model.Station;
import com.aeroguard.util.DateUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Computes live DashboardSummary metrics exclusively from persistent database records.
 */
public class DashboardService {

    private final StationService stationService;
    private final SensorService sensorService;
    private final ReadingService readingService;
    private final AlertService alertService;
    private final AnalyticsService analyticsService;
    private final RecommendationService recommendationService;
    private final SettingsService settingsService;

    public DashboardService(StationService stationService, SensorService sensorService,
                            ReadingService readingService, AlertService alertService,
                            AnalyticsService analyticsService, RecommendationService recommendationService,
                            SettingsService settingsService) {
        this.stationService = stationService;
        this.sensorService = sensorService;
        this.readingService = readingService;
        this.alertService = alertService;
        this.analyticsService = analyticsService;
        this.recommendationService = recommendationService;
        this.settingsService = settingsService;
    }

    public DashboardSummary loadDashboardSummary() throws AeroGuardException {
        AppSettings settings = settingsService.getSettings();
        List<Station> stations = stationService.getAllStations();
        List<BaseSensor> sensors = sensorService.getAllSensors();
        List<BaseAlert> activeAlerts = alertService.getActiveAlerts();
        List<Reading> recentReadings = readingService.getReadings(null, null, null, null, null, 25);
        int totalReadings = readingService.countAllReadings();

        int onlineStations = (int) stations.stream().filter(s -> s.getStatus() == StationStatus.ONLINE).count();
        int activeSensors = (int) sensors.stream().filter(s -> s.getStatus() == SensorStatus.ONLINE).count();
        int criticalAlerts = (int) activeAlerts.stream()
                .filter(a -> a.getSeverity() == AlertSeverity.SEVERE || a.getSeverity() == AlertSeverity.VERY_POOR)
                .count();

        List<DashboardSummary.StationHealthRow> healthRows = new ArrayList<>();
        int sumAqi = 0;
        int counted = 0;
        Map<PollutantType, Integer> domFreq = new EnumMap<>(PollutantType.class);
        Reading worstReading = null;
        Station worstStation = null;

        for (Station st : stations) {
            Optional<Reading> latestOpt = readingService.getLatestForStation(st.getId());
            if (latestOpt.isPresent()) {
                Reading r = latestOpt.get();
                sumAqi += r.getAqiValue();
                counted++;
                domFreq.merge(r.getDominantPollutant(), 1, Integer::sum);
                if (worstReading == null || r.getAqiValue() > worstReading.getAqiValue()) {
                    worstReading = r;
                    worstStation = st;
                }
                healthRows.add(new DashboardSummary.StationHealthRow(
                        st.getId(), st.getStationCode(), st.getName(), st.getZone(),
                        st.getStatus().getDisplayName(), r.getAqiValue(), r.getAqiCategory(),
                        r.getDominantPollutant(),
                        String.format("%.1f C / %.0f%%", r.getTemperature(), r.getHumidity()),
                        DateUtil.formatShort(r.getRecordedAt())));
            } else {
                healthRows.add(new DashboardSummary.StationHealthRow(
                        st.getId(), st.getStationCode(), st.getName(), st.getZone(),
                        st.getStatus().getDisplayName(), 0, AQICategory.GOOD,
                        PollutantType.PM2_5, "—", "No readings"));
            }
        }

        int avgAqi = counted > 0 ? (int) Math.round((double) sumAqi / counted) : 0;
        AQICategory avgCategory = AQICategory.fromAqi(avgAqi);
        PollutantType dominantPollutant = domFreq.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(PollutantType.PM2_5);

        LocalDate from14 = LocalDate.now().minusDays(14);
        LocalDate today = LocalDate.now();
        Map<String, Double> dailyTrend = analyticsService.computeAqiTrend(
                null, AnalyticsService.TrendPeriod.DAILY, null, from14, today);
        Map<AQICategory, Integer> categoryDist = analyticsService.computeCategoryDistribution(null, from14, today);

        Map<PollutantType, Double> avgPollutants = new EnumMap<>(PollutantType.class);
        for (PollutantType p : PollutantType.values()) {
            double mean = recentReadings.stream().mapToDouble(r -> r.getConcentrationFor(p)).average().orElse(0.0);
            avgPollutants.put(p, Math.round(mean * 10.0) / 10.0);
        }

        Recommendation activeRec;
        if (worstStation != null && worstReading != null) {
            String reason = String.format("Driven by peak station %s (AQI %d, %s — dominant %s).",
                    worstStation.getName(), worstReading.getAqiValue(),
                    worstReading.getAqiCategory().getLabel(),
                    worstReading.getDominantPollutant().getDisplayName());
            activeRec = recommendationService.getAdvisoryForCondition(
                    worstReading.getAqiCategory(), worstReading.getDominantPollutant(), reason);
        } else {
            activeRec = recommendationService.getAdvisoryForCondition(
                    avgCategory, dominantPollutant, "Baseline network advisory.");
        }

        return new DashboardSummary(
                settings.getCityName(),
                stations.size(), onlineStations,
                sensors.size(), activeSensors,
                totalReadings, avgAqi, avgCategory,
                activeAlerts.size(), criticalAlerts,
                dominantPollutant, healthRows, recentReadings,
                dailyTrend, avgPollutants, categoryDist, activeRec);
    }
}
