package com.aeroguard.controller;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.model.User;
import com.aeroguard.service.AppContext;
import com.aeroguard.service.SimulationService;
import com.aeroguard.view.MainLayoutView;
import javafx.application.Platform;
import javafx.scene.Parent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Coordinates the persistent AeroGuard desktop shell, polymorphic ScreenController routing,
 * live database health status, and real-time SimulationListener updates on the JavaFX thread.
 */
public class MainLayoutController implements SimulationService.SimulationListener {

    private final AppContext context;
    private final MainLayoutView view;
    private final Runnable onLogout;

    private final Map<String, ScreenController> screens = new LinkedHashMap<>();
    private final Map<String, String> titles = new LinkedHashMap<>();
    private String activeKey = "DASHBOARD";

    public MainLayoutController(AppContext context, User authenticatedUser, Runnable onLogout) {
        this.context = context;
        this.view = new MainLayoutView();
        this.onLogout = onLogout;

        view.setUserHeader(authenticatedUser.getFullName(), authenticatedUser.getRole().getDisplayName());
        registerScreens();
        bindEvents();

        context.getSimulationService().addListener(this);
        updateDatabaseBadgeAsync();
        navigate("DASHBOARD");
    }

    public Parent getRoot() {
        return view.getRoot();
    }

    private void registerScreens() {
        register("DASHBOARD", "Environmental Dashboard", new DashboardController(context, this::setBusy));
        register("STATIONS", "Monitoring Stations", new StationController(context, this::setBusy));
        register("SENSORS", "Sensor Inventory & Health", new SensorController(context, this::setBusy));
        register("READINGS", "Pollution Readings", new ReadingController(context, this::setBusy));
        register("ALERTS", "Alerts & Incident Workflow", new AlertController(context, this::setBusy));
        register("ANALYTICS", "Historical Analytics & Charts", new AnalyticsController(context, this::setBusy));
        register("HOTSPOTS", "Pollution Hotspot Analysis", new HotspotController(context, this::setBusy));
        register("RECOMMENDATIONS", "Health & Mitigation Advisories", new RecommendationController(context, this::setBusy));
        register("SIMULATION", "Multithreaded Sensor Simulator", new SimulationController(context, this::setBusy));
        register("REPORTS", "Reports, CSV Exports & Audit Logs", new ReportController(context, this::setBusy));
        register("SETTINGS", "Settings, Users & Database Diagnostics",
                new SettingsController(context, this::setBusy, this::updateDatabaseBadgeAsync));
    }

    private void register(String key, String title, ScreenController controller) {
        screens.put(key, controller);
        titles.put(key, title);
    }

    private void bindEvents() {
        view.getNavButtons().forEach((key, btn) -> btn.setOnAction(e -> navigate(key)));
        view.getRetryDbButton().setOnAction(e -> updateDatabaseBadgeAsync());
        view.getLogoutButton().setOnAction(e -> {
            context.getSimulationService().removeListener(this);
            context.getSimulationService().stop();
            context.getAuthService().logout();
            onLogout.run();
        });
    }

    public void navigate(String key) {
        ScreenController ctrl = screens.get(key);
        if (ctrl == null) return;
        activeKey = key;
        view.setActiveNav(key, titles.getOrDefault(key, "AeroGuard"));
        view.setContent(ctrl.getViewNode());
        ctrl.refresh();
    }

    public void setBusy(boolean loading, String message) {
        Platform.runLater(() -> view.setLoading(loading, message));
    }

    public void updateDatabaseBadgeAsync() {
        context.getTaskRunner().runAsync(
                () -> DatabaseConfig.getInstance().checkConnectionStatus(),
                status -> view.setDatabaseBadge(status.isConnected() && status.isTablesReady(), status.getEndpoint()),
                err -> view.setDatabaseBadge(false, "Error")
        );
    }

    @Override
    public void onReadingGenerated(Station station, Reading reading, AQIAlert alert, int sessionCount) {
        Platform.runLater(() -> {
            view.setSimulatorBadge(context.getSimulationService().isRunning(),
                    context.getSimulationService().getCurrentScenario().getDisplayName());
            view.setLoading(false, String.format(
                    "Simulated reading persisted for %s (AQI %d - %s)%s",
                    station.getStationCode(), reading.getAqiValue(), reading.getAqiCategory().getLabel(),
                    alert != null ? " | ALERT TRIGGERED!" : ""));
            if ("DASHBOARD".equals(activeKey) || "READINGS".equals(activeKey) || "ALERTS".equals(activeKey)) {
                ScreenController ctrl = screens.get(activeKey);
                if (ctrl != null) ctrl.refresh();
            }
        });
    }

    @Override
    public void onSimulationStopped(String reason) {
        Platform.runLater(() -> {
            view.setSimulatorBadge(false, "");
            view.setLoading(false, reason);
        });
    }

    @Override
    public void onSimulationError(String errorMessage) {
        Platform.runLater(() -> view.setLoading(false, "Simulator notice: " + errorMessage));
    }
}
