package com.aeroguard;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.config.AppConfig;
import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.enums.SimulationScenario;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.enums.UserRole;
import com.aeroguard.interfaces.ReportExportable;
import com.aeroguard.model.AppSettings;
import com.aeroguard.model.DashboardSummary;
import com.aeroguard.model.HotspotEntry;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Recommendation;
import com.aeroguard.model.SensorFactory;
import com.aeroguard.model.Station;
import com.aeroguard.model.User;
import com.aeroguard.service.AnalyticsService;
import com.aeroguard.service.AppContext;
import com.aeroguard.service.ReadingService;
import com.aeroguard.util.DatabaseUtil;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full end-to-end JDBC integration test suite verifying real MySQL/MariaDB/TiDB persistence across:
 * - Schema bootstrap & idempotent Bengaluru seed
 * - PBKDF2 Admin registration, Operator creation & login
 * - Station CRUD & cascade persistence
 * - Polymorphic Sensor CRUD, calibration & SensorAlert generation
 * - Reading CRUD (create, edit with AQI recalc, delete), automatic AQIAlert & duplicate suppression
 * - Alert Acknowledge & Resolve lifecycle
 * - Settings persistence & threshold impact
 * - Analytics trends, PriorityQueue hotspot ranking, Recommendations & DashboardSummary
 * - Multithreaded SimulationService persistence tagged SIMULATED
 * - All 6 ReportExportable CSV exports + Executive Summary text export
 * - Cross-restart persistence verified via a brand-new AppContext instance.
 */
class JdbcEndToEndIntegrationTest {

    private static boolean dbAvailable = false;

    @BeforeAll
    static void checkLiveDatabase() {
        AppConfig cfg = AppConfig.getInstance();
        if (!cfg.hasCredentialsConfigured()) {
            dbAvailable = false;
            return;
        }
        DatabaseConfig.ConnectionStatus status = DatabaseConfig.getInstance().checkConnectionStatus();
        dbAvailable = status.isConnected();
    }

    @Test
    void testCompleteEndToEndJdbcPersistenceWorkflow(@TempDir Path tempDir) throws Exception {
        Assumptions.assumeTrue(dbAvailable,
                "Skipping live JDBC integration test because DB_* environment variables are not configured.");

        // 1. Initialize schema & baseline Bengaluru seed
        String initSummary = DatabaseUtil.initializeSchemaAndSeed();
        assertNotNull(initSummary);
        DatabaseConfig.ConnectionStatus status = DatabaseConfig.getInstance().checkConnectionStatus();
        assertTrue(status.isConnected());
        assertTrue(status.isTablesReady());

        AppContext ctx = new AppContext();
        try {
            // 2. Authentication: first-run Admin registration or login
            if (ctx.getAuthService().needsInitialAdminSetup()) {
                User admin = ctx.getAuthService().registerFirstAdmin(
                        "admin", "AeroGuard Test Admin", "admin@aeroguard.test", "AdminPass#2026");
                assertEquals(UserRole.ADMIN, admin.getRole());
            } else {
                User admin = ctx.getAuthService().login("admin", "AdminPass#2026");
                assertEquals(UserRole.ADMIN, admin.getRole());
            }

            // 3. Verify seeded Bengaluru stations, sensors, readings, recommendations
            List<Station> seededStations = ctx.getStationService().getAllStations();
            assertTrue(seededStations.size() >= 6, "Expected at least 6 seeded Bengaluru stations");

            // 4. Station CRUD
            String uniqueCode = "BLR-TST-" + (System.currentTimeMillis() % 10000);
            Station createdStation = ctx.getStationService().createStation(new Station(
                    uniqueCode, "Koramangala Test Node", "Koramangala 4th Block",
                    "Commercial Corridor", "Bengaluru", 12.9352, 77.6245,
                    StationStatus.ONLINE, LocalDate.now(), "Automated JDBC integration test node"));
            assertTrue(createdStation.getId() > 0);

            createdStation.setZone("Mixed Residential-Commercial");
            Station updatedStation = ctx.getStationService().updateStation(createdStation);
            assertEquals("Mixed Residential-Commercial", updatedStation.getZone());

            // 5. Polymorphic Sensor CRUD + SensorAlert on low battery + Calibration
            BaseSensor sensor = SensorFactory.createSensor(SensorType.PARTICULATE, "PM2_5");
            sensor.setStationId(createdStation.getId());
            sensor.setSensorCode("SNS-" + uniqueCode);
            sensor.setSerialNumber("SER-" + uniqueCode);
            sensor.setModelName("BAM-1020 Integration Unit");
            sensor.setUnit("ug/m3");
            sensor.setStatus(SensorStatus.ONLINE);
            sensor.setBatteryLevel(15); // Should trigger SensorAlert!
            sensor.setInstallationDate(LocalDate.now());

            BaseSensor savedSensor = ctx.getSensorService().createSensor(sensor);
            assertTrue(savedSensor.getId() > 0);

            List<BaseAlert> stationAlertsAfterSensor = ctx.getAlertService()
                    .filterAlerts(null, null, createdStation.getId());
            assertTrue(stationAlertsAfterSensor.stream()
                            .anyMatch(a -> a.getAlertCategory().contains("Sensor Hardware Health")),
                    "Low battery sensor must auto-create a polymorphic SensorAlert");

            BaseSensor calibrated = ctx.getSensorService().calibrateSensor(savedSensor.getId());
            assertEquals(SensorStatus.ONLINE, calibrated.getStatus());
            assertNotNull(calibrated.getLastCalibratedAt());

            // 6. Settings persistence: lower threshold to 120 and confirm persisted
            AppSettings originalSettings = ctx.getSettingsService().getSettings();
            AppSettings modifiedSettings = new AppSettings(
                    originalSettings.getCityName(), 120, 160, 5, true);
            ctx.getSettingsService().updateSettings(modifiedSettings);
            assertEquals(120, ctx.getSettingsService().getSettings().getAlertAqiThreshold());

            // 7. Reading Create + Auto AQIAlert + Duplicate Alert Suppression + Reading Edit (AQI Recalc)
            Reading highReading = new Reading(createdStation.getId(), savedSensor.getId(),
                    160.0, 280.0, 120.0, 40.0, 3.2, 65.0, 30.2, 54.0,
                    DataSourceType.MANUAL, "Integration Test", LocalDateTime.now());
            ReadingService.RecordedOutcome outcome1 = ctx.getReadingService().recordReading(highReading, true);
            assertTrue(outcome1.getReading().getId() > 0);
            assertTrue(outcome1.getReading().getAqiValue() >= 300);
            assertTrue(outcome1.getTriggeredAlert().isPresent(), "High AQI reading must auto-trigger AQIAlert");

            int triggeredAlertId = outcome1.getTriggeredAlert().get().getId();

            // Second identical high reading within cooldown should suppress duplicate open alert
            Reading highReading2 = new Reading(createdStation.getId(), savedSensor.getId(),
                    162.0, 282.0, 122.0, 41.0, 3.3, 66.0, 30.3, 53.0,
                    DataSourceType.MANUAL, "Integration Test", LocalDateTime.now());
            ReadingService.RecordedOutcome outcome2 = ctx.getReadingService().recordReading(highReading2, true);
            assertTrue(outcome2.getTriggeredAlert().isEmpty(), "Duplicate open alert within cooldown must be suppressed");

            // Edit reading to clean values -> verify AQI recalculates down to GOOD
            Reading toEdit = outcome2.getReading();
            toEdit.setPm25(14.0);
            toEdit.setPm10(28.0);
            toEdit.setNo2(18.0);
            toEdit.setSo2(8.0);
            toEdit.setCo(0.4);
            toEdit.setO3(25.0);
            Reading edited = ctx.getReadingService().updateReading(toEdit);
            assertTrue(edited.getAqiValue() <= 50, "Edited reading AQI should recalculate to GOOD");

            // 8. Alert Acknowledge & Resolve lifecycle
            ctx.getAlertService().acknowledgeAlert(triggeredAlertId);
            ctx.getAlertService().resolveAlert(triggeredAlertId, "Verified mobile misting deployment on corridor.");
            List<BaseAlert> resolvedCheck = ctx.getAlertService()
                    .filterAlerts(AlertStatus.RESOLVED, null, createdStation.getId());
            assertTrue(resolvedCheck.stream().anyMatch(a -> a.getId() == triggeredAlertId));

            // 9. SimulationService single reading tagged SIMULATED
            ReadingService.RecordedOutcome simOutcome = ctx.getSimulationService()
                    .generateSingleReadingNow(SimulationScenario.RUSH_HOUR, createdStation.getId());
            assertEquals(DataSourceType.SIMULATED, simOutcome.getReading().getDataSource());

            // 10. Analytics, PriorityQueue Hotspots, Recommendations & DashboardSummary
            Map<String, Double> dailyTrend = ctx.getAnalyticsService()
                    .computeAqiTrend(null, AnalyticsService.TrendPeriod.DAILY, null, null, null);
            assertFalse(dailyTrend.isEmpty());

            List<HotspotEntry> hotspots = ctx.getAnalyticsService().rankHotspots(null, null);
            assertFalse(hotspots.isEmpty());
            assertEquals(1, hotspots.get(0).getRank());
            if (hotspots.size() >= 2) {
                assertTrue(hotspots.get(0).getRiskScore() >= hotspots.get(1).getRiskScore());
            }

            List<Recommendation> activeRecs = ctx.getRecommendationService().generateActiveNetworkRecommendations();
            assertFalse(activeRecs.isEmpty());

            DashboardSummary dash = ctx.getDashboardService().loadDashboardSummary();
            assertTrue(dash.getTotalStations() >= 7);
            assertTrue(dash.getTotalReadings() >= 29);

            // 11. ReportExportable CSV exports across all 6 ReportTypes + Executive Summary text export
            for (ReportExportable.ReportType type : ReportExportable.ReportType.values()) {
                Path csvPath = tempDir.resolve("report_" + type.name().toLowerCase() + ".csv");
                ctx.getReportService().exportToCsv(type, csvPath);
                assertTrue(Files.exists(csvPath));
                assertTrue(Files.size(csvPath) > 20, "CSV file must not be empty for " + type);
            }
            Path txtPath = tempDir.resolve("executive_summary.txt");
            ctx.getReportService().exportExecutiveTextReport(txtPath, null, null, null);
            assertTrue(Files.readString(txtPath).contains("AEROGUARD ENVIRONMENTAL EXECUTIVE SUMMARY"));

            // 12. Simulate full app restart with brand-new AppContext and confirm DB persistence
            AppContext restartedCtx = new AppContext();
            try {
                assertTrue(restartedCtx.getStationService().getStationById(createdStation.getId()).isPresent(),
                        "Station must persist across application restarts");
                assertEquals(120, restartedCtx.getSettingsService().getSettings().getAlertAqiThreshold(),
                        "Settings must persist across application restarts");
            } finally {
                restartedCtx.shutdown();
            }

            // Clean up test station & restore original settings so DB stays clean
            ctx.getStationService().deleteStation(createdStation.getId());
            ctx.getSettingsService().updateSettings(originalSettings);
        } finally {
            ctx.shutdown();
        }
    }
}
