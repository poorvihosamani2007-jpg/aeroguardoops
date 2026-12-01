package com.aeroguard.service;

import com.aeroguard.dao.AlertDAO;
import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.ReadingDAO;
import com.aeroguard.dao.RecommendationDAO;
import com.aeroguard.dao.SensorDAO;
import com.aeroguard.dao.SettingsDAO;
import com.aeroguard.dao.StationDAO;
import com.aeroguard.dao.UserDAO;
import com.aeroguard.interfaces.AQICalculable;
import com.aeroguard.util.AsyncTaskRunner;

/**
 * Dependency injection container composing JDBC DAOs, domain services, and background thread pools.
 */
public class AppContext {

    private final AsyncTaskRunner taskRunner;

    private final StationDAO stationDAO;
    private final SensorDAO sensorDAO;
    private final ReadingDAO readingDAO;
    private final AlertDAO alertDAO;
    private final RecommendationDAO recommendationDAO;
    private final SettingsDAO settingsDAO;
    private final UserDAO userDAO;
    private final AuditLogDAO auditLogDAO;

    private final AQICalculable aqiService;
    private final AuthService authService;
    private final SettingsService settingsService;
    private final StationService stationService;
    private final SensorService sensorService;
    private final AlertService alertService;
    private final ReadingService readingService;
    private final AnalyticsService analyticsService;
    private final RecommendationService recommendationService;
    private final SimulationService simulationService;
    private final ReportService reportService;
    private final DashboardService dashboardService;

    public AppContext() {
        this.taskRunner = new AsyncTaskRunner();

        this.stationDAO = new StationDAO();
        this.sensorDAO = new SensorDAO();
        this.readingDAO = new ReadingDAO();
        this.alertDAO = new AlertDAO();
        this.recommendationDAO = new RecommendationDAO();
        this.settingsDAO = new SettingsDAO();
        this.userDAO = new UserDAO();
        this.auditLogDAO = new AuditLogDAO();

        this.aqiService = new AQIService();
        this.authService = new AuthService(userDAO, auditLogDAO);
        this.settingsService = new SettingsService(settingsDAO, auditLogDAO, authService);
        this.stationService = new StationService(stationDAO, auditLogDAO, authService);
        this.sensorService = new SensorService(sensorDAO, stationDAO, alertDAO, auditLogDAO, authService);
        this.alertService = new AlertService(alertDAO, auditLogDAO, authService);
        this.readingService = new ReadingService(
                readingDAO, stationDAO, sensorDAO, alertDAO, aqiService,
                settingsService, auditLogDAO, authService);
        this.analyticsService = new AnalyticsService(readingService, stationService, settingsService);
        this.recommendationService = new RecommendationService(
                recommendationDAO, stationService, sensorService, readingService,
                alertService, settingsService, auditLogDAO, authService);
        this.simulationService = new SimulationService(stationService, sensorService, readingService);
        this.reportService = new ReportService(
                stationService, sensorService, readingService, alertService,
                analyticsService, settingsService, auditLogDAO, authService);
        this.dashboardService = new DashboardService(
                stationService, sensorService, readingService, alertService,
                analyticsService, recommendationService, settingsService);
    }

    public AsyncTaskRunner getTaskRunner() { return taskRunner; }
    public AQICalculable getAqiService() { return aqiService; }
    public AuthService getAuthService() { return authService; }
    public SettingsService getSettingsService() { return settingsService; }
    public StationService getStationService() { return stationService; }
    public SensorService getSensorService() { return sensorService; }
    public AlertService getAlertService() { return alertService; }
    public ReadingService getReadingService() { return readingService; }
    public AnalyticsService getAnalyticsService() { return analyticsService; }
    public RecommendationService getRecommendationService() { return recommendationService; }
    public SimulationService getSimulationService() { return simulationService; }
    public ReportService getReportService() { return reportService; }
    public DashboardService getDashboardService() { return dashboardService; }

    public void shutdown() {
        simulationService.shutdown();
        taskRunner.shutdown();
    }
}
