package com.aeroguard.service;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.interfaces.ReportExportable;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.AppSettings;
import com.aeroguard.model.AuditLog;
import com.aeroguard.model.Reading;
import com.aeroguard.model.SensorAlert;
import com.aeroguard.model.Station;
import com.aeroguard.model.StationAnalytics;
import com.aeroguard.util.CSVExporter;
import com.aeroguard.util.DateUtil;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Implements ReportExportable with overloaded export methods and real Java file handling
 * for CSV exports across Stations, Sensors, Readings, AQI Trends, Alerts, and Analytics Summaries.
 */
public class ReportService implements ReportExportable {

    private final StationService stationService;
    private final SensorService sensorService;
    private final ReadingService readingService;
    private final AlertService alertService;
    private final AnalyticsService analyticsService;
    private final SettingsService settingsService;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public ReportService(StationService stationService, SensorService sensorService,
                         ReadingService readingService, AlertService alertService,
                         AnalyticsService analyticsService, SettingsService settingsService,
                         AuditLogDAO auditLogDAO, AuthService authService) {
        this.stationService = stationService;
        this.sensorService = sensorService;
        this.readingService = readingService;
        this.alertService = alertService;
        this.analyticsService = analyticsService;
        this.settingsService = settingsService;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    @Override
    public Path exportToCsv(ReportType type, Path targetFile) throws AeroGuardException {
        return exportToCsv(type, targetFile, null, null, null);
    }

    @Override
    public Path exportToCsv(ReportType type, Path targetFile, Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<String> headers = getColumnHeaders(type);
        List<List<String>> rows = buildRows(type, stationId, from, to);
        Path saved = CSVExporter.writeCsv(targetFile, headers, rows);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "EXPORT_CSV", "REPORT", type.name(),
                "Exported " + rows.size() + " rows of " + type.getDisplayName() + " to " + saved.getFileName());
        return saved;
    }

    public Path exportExecutiveTextReport(Path targetFile, Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        String content = buildExecutiveSummary(stationId, from, to);
        Path saved = CSVExporter.writeTextFile(targetFile, content);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "EXPORT_TEXT_REPORT", "REPORT", "EXECUTIVE_SUMMARY",
                "Exported executive text summary to " + saved.getFileName());
        return saved;
    }

    public List<AuditLog> getRecentAuditLogs(int limit) throws AeroGuardException {
        return auditLogDAO.findRecent(limit);
    }

    @Override
    public List<String> getColumnHeaders(ReportType type) {
        return switch (type) {
            case STATIONS -> List.of("ID", "Station Code", "Name", "Area", "Zone", "City",
                    "Latitude", "Longitude", "Status", "Installed Date", "Sensors", "Readings", "Latest AQI");
            case SENSORS -> List.of("ID", "Sensor Code", "Serial Number", "Station", "Model",
                    "Hardware Class", "Type", "Pollutant", "Unit", "Status", "Battery (%)", "Last Calibrated");
            case READINGS -> List.of("ID", "Recorded At", "Station Code", "Station Name", "Sensor",
                    "PM2.5", "PM10", "NO2", "SO2", "CO", "O3", "Temp (C)", "Humidity (%)",
                    "AQI", "Category", "Dominant Pollutant", "Data Source", "Recorded By");
            case AQI_TRENDS -> List.of("Date", "Average AQI", "Category");
            case ALERTS -> List.of("ID", "Triggered At", "Alert Category", "Station", "Severity",
                    "Status", "AQI", "Pollutant", "Observed", "Threshold", "Title", "Resolution Notes");
            case ANALYTICS -> List.of("Station Code", "Station Name", "Zone", "Readings",
                    "Avg AQI", "Min AQI", "Max AQI", "Avg PM2.5", "Avg PM10", "Avg NO2",
                    "Avg SO2", "Avg CO", "Avg O3", "Dominant Pollutant", "Exceedances");
        };
    }

    @Override
    public String buildTextPreview(ReportType type, Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<String> headers = getColumnHeaders(type);
        List<List<String>> rows = buildRows(type, stationId, from, to);

        StringBuilder sb = new StringBuilder();
        sb.append("================================================================================\n");
        sb.append("  AEROGUARD — ").append(type.getDisplayName().toUpperCase()).append('\n');
        sb.append("  Generated: ").append(DateUtil.formatDateTime(LocalDateTime.now())).append('\n');
        sb.append("  Filter: Station=").append(stationId != null ? ("#" + stationId) : "All")
                .append(" | From=").append(from != null ? from : "Beginning")
                .append(" | To=").append(to != null ? to : "Latest").append('\n');
        sb.append("  Total Records: ").append(rows.size()).append('\n');
        sb.append("================================================================================\n\n");
        sb.append(String.join(" | ", headers)).append('\n');
        sb.append("-".repeat(90)).append('\n');

        int previewLimit = Math.min(rows.size(), 60);
        for (int i = 0; i < previewLimit; i++) {
            sb.append(String.join(" | ", rows.get(i))).append('\n');
        }
        if (rows.size() > previewLimit) {
            sb.append("\n... ").append(rows.size() - previewLimit)
                    .append(" more row(s) included in full CSV export ...\n");
        }
        return sb.toString();
    }

    public String buildExecutiveSummary(Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        AppSettings settings = settingsService.getSettings();
        List<Station> stations = stationService.getAllStations();
        List<BaseSensor> sensors = sensorService.getAllSensors();
        List<Reading> readings = readingService.getReadings(stationId, from, to);
        List<BaseAlert> alerts = alertService.filterAlerts(null, null, stationId);
        List<StationAnalytics> analytics = analyticsService.computeStationComparisons(from, to);

        double avgAqi = readings.stream().mapToInt(Reading::getAqiValue).average().orElse(0.0);
        int maxAqi = readings.stream().mapToInt(Reading::getAqiValue).max().orElse(0);
        long openAlerts = alerts.stream().filter(a -> a.getStatus().name().equals("OPEN")).count();

        StringBuilder sb = new StringBuilder();
        sb.append("================================================================================\n");
        sb.append("  AEROGUARD ENVIRONMENTAL EXECUTIVE SUMMARY REPORT\n");
        sb.append("  Network: ").append(settings.getCityName()).append('\n');
        sb.append("  Generated At: ").append(DateUtil.formatDateTime(LocalDateTime.now())).append('\n');
        sb.append("================================================================================\n\n");
        sb.append("1. NETWORK SNAPSHOT\n");
        sb.append("   - Monitoring Stations : ").append(stations.size()).append('\n');
        sb.append("   - Deployed Sensors    : ").append(sensors.size()).append('\n');
        sb.append("   - Filtered Readings   : ").append(readings.size()).append('\n');
        sb.append("   - Mean / Peak AQI     : ").append(String.format("%.1f / %d", avgAqi, maxAqi)).append('\n');
        sb.append("   - Alerts (Open/Total) : ").append(openAlerts).append(" / ").append(alerts.size()).append('\n');
        sb.append("   - Configured Threshold: AQI >= ").append(settings.getAlertAqiThreshold()).append("\n\n");

        sb.append("2. STATION-WISE ANALYTICS RANKING\n");
        for (StationAnalytics sa : analytics) {
            sb.append(String.format("   - %-10s | %-28s | Avg AQI: %5.1f | Max: %3d | Dominant: %-5s | Exceedances: %d%n",
                    sa.getStationCode(), sa.getStationName(), sa.getAvgAqi(), sa.getMaxAqi(),
                    sa.getDominantPollutant().getDisplayName(), sa.getExceedanceCount()));
        }
        return sb.toString();
    }

    private List<List<String>> buildRows(ReportType type, Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<List<String>> rows = new ArrayList<>();
        switch (type) {
            case STATIONS -> {
                for (Station s : stationService.getAllStations()) {
                    if (stationId != null && s.getId() != stationId) continue;
                    rows.add(List.of(
                            String.valueOf(s.getId()), s.getStationCode(), s.getName(), s.getArea(),
                            s.getZone(), s.getCity(), String.format("%.6f", s.getLatitude()),
                            String.format("%.6f", s.getLongitude()), s.getStatus().name(),
                            DateUtil.formatDate(s.getInstallationDate()), String.valueOf(s.getSensorCount()),
                            String.valueOf(s.getReadingCount()),
                            s.getLatestAqi() != null ? String.valueOf(s.getLatestAqi()) : ""));
                }
            }
            case SENSORS -> {
                for (BaseSensor s : sensorService.filterSensors(stationId, null, null)) {
                    rows.add(List.of(
                            String.valueOf(s.getId()), s.getSensorCode(), s.getSerialNumber(),
                            s.getStationName() != null ? s.getStationName() : String.valueOf(s.getStationId()),
                            s.getModelName(), s.getClass().getSimpleName(), s.getSensorType().name(),
                            s.getMeasuredPollutantCode(), s.getUnit(), s.getStatus().name(),
                            String.valueOf(s.getBatteryLevel()), DateUtil.formatDateTime(s.getLastCalibratedAt())));
                }
            }
            case READINGS -> {
                for (Reading r : readingService.getReadings(stationId, from, to)) {
                    rows.add(List.of(
                            String.valueOf(r.getId()), DateUtil.formatDateTime(r.getRecordedAt()),
                            nvl(r.getStationCode()), nvl(r.getStationName()), nvl(r.getSensorCode()),
                            fmt1(r.getPm25()), fmt1(r.getPm10()), fmt1(r.getNo2()), fmt1(r.getSo2()),
                            fmt2(r.getCo()), fmt1(r.getO3()), fmt1(r.getTemperature()), fmt1(r.getHumidity()),
                            String.valueOf(r.getAqiValue()), r.getAqiCategory().getLabel(),
                            r.getDominantPollutant().getDisplayName(), r.getDataSource().name(),
                            nvl(r.getRecordedBy())));
                }
            }
            case AQI_TRENDS -> {
                Map<String, Double> trend = analyticsService.computeAqiTrend(
                        stationId, AnalyticsService.TrendPeriod.DAILY, null, from, to);
                for (Map.Entry<String, Double> e : trend.entrySet()) {
                    rows.add(List.of(
                            e.getKey(), fmt1(e.getValue()),
                            com.aeroguard.enums.AQICategory.fromAqi((int) Math.round(e.getValue())).getLabel()));
                }
            }
            case ALERTS -> {
                for (BaseAlert a : alertService.filterAlerts(null, null, stationId)) {
                    if (from != null && a.getTriggeredAt().toLocalDate().isBefore(from)) continue;
                    if (to != null && a.getTriggeredAt().toLocalDate().isAfter(to)) continue;
                    String aqiCol = a instanceof AQIAlert aq ? String.valueOf(aq.getAqiValue()) : "";
                    String polCol = a instanceof AQIAlert aq && aq.getPollutant() != null ? aq.getPollutant().getDisplayName() : "HARDWARE";
                    String obsCol = a instanceof AQIAlert aq && aq.getObservedValue() != null
                            ? fmt1(aq.getObservedValue())
                            : (a instanceof SensorAlert sa ? sa.getBatteryLevel() + "%" : "");
                    String thrCol = a instanceof AQIAlert aq ? String.valueOf(aq.getThresholdValue()) : "25%";
                    rows.add(List.of(
                            String.valueOf(a.getId()), DateUtil.formatDateTime(a.getTriggeredAt()),
                            a.getAlertCategory(), nvl(a.getStationName()), a.getSeverity().name(),
                            a.getStatus().name(), aqiCol, polCol, obsCol, thrCol,
                            nvl(a.getTitle()), nvl(a.getResolutionNotes())));
                }
            }
            case ANALYTICS -> {
                for (StationAnalytics sa : analyticsService.computeStationComparisons(from, to)) {
                    if (stationId != null && sa.getStationId() != stationId) continue;
                    rows.add(List.of(
                            sa.getStationCode(), sa.getStationName(), sa.getZone(),
                            String.valueOf(sa.getTotalReadings()), fmt1(sa.getAvgAqi()),
                            String.valueOf(sa.getMinAqi()), String.valueOf(sa.getMaxAqi()),
                            fmt1(sa.getAvgPm25()), fmt1(sa.getAvgPm10()), fmt1(sa.getAvgNo2()),
                            fmt1(sa.getAvgSo2()), fmt2(sa.getAvgCo()), fmt1(sa.getAvgO3()),
                            sa.getDominantPollutant().getDisplayName(), String.valueOf(sa.getExceedanceCount())));
                }
            }
        }
        return rows;
    }

    private String nvl(String s) { return s == null ? "" : s; }
    private String fmt1(double v) { return String.format("%.1f", v); }
    private String fmt2(double v) { return String.format("%.2f", v); }
}
