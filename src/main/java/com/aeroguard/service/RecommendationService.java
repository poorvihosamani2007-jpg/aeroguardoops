package com.aeroguard.service;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.RecommendationDAO;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.interfaces.RecommendationProvider;
import com.aeroguard.model.AppSettings;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Recommendation;
import com.aeroguard.model.Station;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Generates contextual health, environmental, and sensor-maintenance recommendations
 * backed by the persistent `recommendations` table and live database conditions.
 */
public class RecommendationService implements RecommendationProvider {

    private final RecommendationDAO recommendationDAO;
    private final StationService stationService;
    private final SensorService sensorService;
    private final ReadingService readingService;
    private final AlertService alertService;
    private final SettingsService settingsService;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public RecommendationService(RecommendationDAO recommendationDAO, StationService stationService,
                                 SensorService sensorService, ReadingService readingService,
                                 AlertService alertService, SettingsService settingsService,
                                 AuditLogDAO auditLogDAO, AuthService authService) {
        this.recommendationDAO = recommendationDAO;
        this.stationService = stationService;
        this.sensorService = sensorService;
        this.readingService = readingService;
        this.alertService = alertService;
        this.settingsService = settingsService;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    public List<Recommendation> getAllAdvisoryMatrix() throws AeroGuardException {
        return recommendationDAO.findAll();
    }

    public boolean updateRecommendationTemplate(Recommendation rec) throws AeroGuardException {
        authService.requireAdmin();
        rec.validate();
        boolean ok = recommendationDAO.update(rec);
        if (ok) {
            auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                    "UPDATE_RECOMMENDATION", "RECOMMENDATION", rec.getAqiCategory().name(),
                    "Updated CPCB advisory template for " + rec.getAqiCategory().getLabel());
        }
        return ok;
    }

    @Override
    public Recommendation getAdvisoryForCondition(AQICategory category, PollutantType dominantPollutant,
                                                  String contextReason) throws AeroGuardException {
        AQICategory safeCat = category != null ? category : AQICategory.GOOD;
        Recommendation rec = recommendationDAO.findByCategory(safeCat).orElseGet(() -> buildFallback(safeCat));
        rec.setTriggerReason(contextReason);
        rec.setPollutantGuidance(pollutantSpecificAdvice(dominantPollutant));
        return rec;
    }

    @Override
    public List<Recommendation> generateActiveNetworkRecommendations() throws AeroGuardException {
        List<Recommendation> active = new ArrayList<>();
        List<Station> stations = stationService.getAllStations();
        List<BaseSensor> sensors = sensorService.getAllSensors();
        List<BaseAlert> openAlerts = alertService.getActiveAlerts();
        AppSettings settings = settingsService.getSettings();

        // 1. Worst station air-quality recommendation
        Station worstStation = null;
        Reading worstReading = null;
        for (Station st : stations) {
            Optional<Reading> latest = readingService.getLatestForStation(st.getId());
            if (latest.isPresent() && (worstReading == null || latest.get().getAqiValue() > worstReading.getAqiValue())) {
                worstReading = latest.get();
                worstStation = st;
            }
        }

        if (worstStation != null && worstReading != null) {
            String reason = String.format(
                    "Peak live station %s (%s) recorded AQI %d (%s) driven by %s (%.1f %s). Alert threshold is %d; %d active alert(s) currently open.",
                    worstStation.getName(), worstStation.getZone(), worstReading.getAqiValue(),
                    worstReading.getAqiCategory().getLabel(), worstReading.getDominantPollutant().getDisplayName(),
                    worstReading.getConcentrationFor(worstReading.getDominantPollutant()),
                    worstReading.getDominantPollutant().getUnit(),
                    settings.getAlertAqiThreshold(), openAlerts.size());
            active.add(getAdvisoryForCondition(worstReading.getAqiCategory(), worstReading.getDominantPollutant(), reason));
        }

        // 2. Threshold exceedance operational advisories for stations above alert threshold
        for (Station st : stations) {
            if (worstStation != null && st.getId() == worstStation.getId()) continue;
            Optional<Reading> latest = readingService.getLatestForStation(st.getId());
            if (latest.isPresent() && latest.get().getAqiValue() >= settings.getAlertAqiThreshold()) {
                Reading r = latest.get();
                String reason = String.format(
                        "Station %s (%s) exceeded threshold (%d) with AQI %d (%s) — Dominant pollutant: %s.",
                        st.getName(), st.getStationCode(), settings.getAlertAqiThreshold(),
                        r.getAqiValue(), r.getAqiCategory().getLabel(), r.getDominantPollutant().getDisplayName());
                active.add(getAdvisoryForCondition(r.getAqiCategory(), r.getDominantPollutant(), reason));
            }
        }

        // 3. Hardware sensor health recommendation if any sensor is faulty, offline, or low battery
        List<BaseSensor> unhealthy = sensors.stream().filter(BaseSensor::needsMaintenanceAttention).toList();
        if (!unhealthy.isEmpty()) {
            String codes = unhealthy.stream()
                    .map(s -> s.getSensorCode() + " (" + s.getStatus().getDisplayName() + ", " + s.getBatteryLevel() + "%)")
                    .reduce((a, b) -> a + ", " + b).orElse("");
            Recommendation hw = new Recommendation();
            hw.setAqiCategory(unhealthy.stream().anyMatch(s -> s.getStatus() == SensorStatus.FAULTY)
                    ? AQICategory.POOR : AQICategory.MODERATE);
            hw.setHeadline("Sensor Network Maintenance Required (" + unhealthy.size() + " Unit(s))");
            hw.setTriggerReason("Hardware telemetry flagged attention needed on: " + codes);
            hw.setOutdoorActivity("Data coverage may be degraded around affected stations until field maintenance completes.");
            hw.setMaskGuidance("Field technicians servicing roadside units should follow standard PPE guidelines.");
            hw.setVentilationAdvice("Cross-check readings from adjacent stations while affected units are recalibrated.");
            hw.setSensitiveGroupsAdvice("Rely on nearest healthy monitoring station until sensor calibration completes.");
            hw.setEnvironmentalAction("Run calibration or battery replacement on flagged sensors from the Sensors module.");
            hw.setPollutantGuidance("Automated sensor health diagnostics — verifies hardware integrity across all deployed subclasses.");
            hw.setDisclaimer("Generated automatically from live AeroGuard sensor health telemetry.");
            active.add(hw);
        }

        if (active.isEmpty()) {
            active.add(getAdvisoryForCondition(AQICategory.GOOD, PollutantType.PM2_5,
                    "All monitoring stations and sensors are operating within healthy air quality thresholds."));
        }
        return active;
    }

    public static String pollutantSpecificAdvice(PollutantType pollutant) {
        if (pollutant == null) {
            return "Maintain routine multi-pollutant monitoring across traffic and industrial zones.";
        }
        return switch (pollutant) {
            case PM2_5 -> "PM2.5 (Fine Particulates): Penetrates deep lungs; prioritize N95/FFP2 filtration, HEPA indoor purifiers, and wet road sweeping.";
            case PM10 -> "PM10 (Coarse Dust): Driven by construction and road resuspension; enforce dust barriers, water misting, and covered material transport.";
            case NO2 -> "NO2 (Nitrogen Dioxide): Traffic combustion marker; avoid prolonged exposure near congested intersections and idling diesel corridors.";
            case SO2 -> "SO2 (Sulfur Dioxide): Industrial emission marker; inspect boiler scrubbers, fuel sulfur compliance, and downwind residential buffers.";
            case CO -> "CO (Carbon Monoxide): Incomplete combustion hazard; avoid enclosed parking/tunnel congestion and ensure fresh indoor ventilation.";
            case O3 -> "O3 (Ground-Level Ozone): Peaks during hot sunny afternoons; schedule outdoor sports in early morning when photochemical ozone is low.";
        };
    }

    private Recommendation buildFallback(AQICategory cat) {
        return new Recommendation(0, cat, cat.getMinAqi(), cat.getMaxAqi(),
                cat.getLabel() + " Air Quality Advisory",
                cat.getHealthImpact(),
                cat.getMinAqi() >= 201 ? "Wear a well-fitted N95/N99 respirator outdoors." : "Optional mask near heavy traffic.",
                cat.getMinAqi() >= 201 ? "Keep windows closed and use indoor filtration." : "Ventilate indoors during cleaner periods.",
                "Children, elderly, and individuals with asthma should follow CPCB precautionary advisories.",
                "Monitor pollution hotspots and control local vehicular/construction emissions.",
                "General informational advice based on CPCB air quality guidelines.",
                null);
    }
}
