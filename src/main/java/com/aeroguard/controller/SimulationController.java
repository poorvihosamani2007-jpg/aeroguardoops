package com.aeroguard.controller;

import com.aeroguard.enums.SimulationScenario;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.service.AppContext;
import com.aeroguard.service.SimulationService;
import com.aeroguard.util.DateUtil;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.SimulationView;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for the multithreaded Sensor Data Simulator screen.
 */
public class SimulationController implements ScreenController, SimulationService.SimulationListener {

    private final AppContext context;
    private final SimulationView view;
    private final BiConsumer<Boolean, String> statusCallback;

    public SimulationController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new SimulationView();
        this.statusCallback = statusCallback;

        context.getSimulationService().addListener(this);
        bindEvents();
    }

    private void bindEvents() {
        view.getScenarioCombo().setOnAction(e -> {
            SimulationScenario sc = view.getScenarioCombo().getValue();
            if (sc != null) {
                view.getScenarioDescLabel().setText(sc.getDescription());
            }
        });

        view.getStartButton().setOnAction(e -> {
            SimulationScenario scenario = view.getScenarioCombo().getValue();
            Station st = view.getStationCombo().getValue();
            Integer stationId = st != null ? st.getId() : null;
            int interval = view.getIntervalSpinner().getValue();
            int maxTicks = view.getMaxReadingsSpinner().getValue();

            context.getSimulationService().start(scenario, stationId, interval, maxTicks);
            view.setRunningState(true, scenario.getDisplayName());
            appendLog("[START] Background ScheduledExecutorService started — Scenario: "
                    + scenario.getDisplayName() + ", Interval: " + interval + "s, Limit: "
                    + (maxTicks == 0 ? "Continuous" : (maxTicks + " readings")));
        });

        view.getStopButton().setOnAction(e -> context.getSimulationService().stop());

        view.getSingleTickButton().setOnAction(e -> {
            SimulationScenario scenario = view.getScenarioCombo().getValue();
            Station st = view.getStationCombo().getValue();
            Integer stationId = st != null ? st.getId() : null;
            statusCallback.accept(true, "Generating single simulated reading...");
            context.getSimulationService().triggerSingleAsync(scenario, stationId);
        });

        view.getClearFeedButton().setOnAction(e -> view.getTelemetryFeedList().getItems().clear());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        boolean canWrite = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canWriteData();
        boolean running = context.getSimulationService().isRunning();
        view.setRunningState(running, context.getSimulationService().getCurrentScenario().getDisplayName());
        if (!canWrite) {
            view.getStartButton().setDisable(true);
            view.getSingleTickButton().setDisable(true);
        } else {
            view.getStartButton().setDisable(running);
            view.getSingleTickButton().setDisable(false);
        }
        view.getSessionCountLabel().setText("Session Generated: "
                + context.getSimulationService().getSessionGeneratedCount() + " readings");

        context.getTaskRunner().runAsync(
                () -> {
                    List<Station> stations = context.getStationService().getAllStations();
                    int defaultInterval = context.getSettingsService().getSettings().getSimulationIntervalSec();
                    return new Object[]{stations, defaultInterval};
                },
                arr -> {
                    @SuppressWarnings("unchecked")
                    List<Station> stations = (List<Station>) arr[0];
                    int defaultInterval = (Integer) arr[1];
                    List<Station> items = new ArrayList<>();
                    items.add(null);
                    items.addAll(stations);
                    Station prev = view.getStationCombo().getValue();
                    view.getStationCombo().setItems(FXCollections.observableArrayList(items));
                    if (prev != null) {
                        stations.stream().filter(s -> s.getId() == prev.getId()).findFirst()
                                .ifPresent(s -> view.getStationCombo().setValue(s));
                    }
                    if (!running) {
                        view.getIntervalSpinner().getValueFactory().setValue(defaultInterval);
                    }
                },
                err -> DialogHelper.showError("Simulator Error", err.getMessage())
        );
    }

    private void appendLog(String line) {
        view.getTelemetryFeedList().getItems().add(0, line);
        if (view.getTelemetryFeedList().getItems().size() > 150) {
            view.getTelemetryFeedList().getItems().remove(150, view.getTelemetryFeedList().getItems().size());
        }
    }

    @Override
    public void onReadingGenerated(Station station, Reading reading, AQIAlert alert, int sessionCount) {
        Platform.runLater(() -> {
            view.getSessionCountLabel().setText("Session Generated: " + sessionCount + " readings");
            String msg = String.format(
                    "[%s] [SIMULATED] %s (%s) | AQI %d (%s) | Dom: %s | PM2.5=%.1f PM10=%.1f NO2=%.1f SO2=%.1f CO=%.2f O3=%.1f%s",
                    DateUtil.formatShort(reading.getRecordedAt()),
                    station.getStationCode(), station.getName(),
                    reading.getAqiValue(), reading.getAqiCategory().getLabel(),
                    reading.getDominantPollutant().getDisplayName(),
                    reading.getPm25(), reading.getPm10(), reading.getNo2(),
                    reading.getSo2(), reading.getCo(), reading.getO3(),
                    alert != null ? ("  >>> ALERT #" + alert.getId() + " (" + alert.getSeverity().getLabel() + ")") : "");
            appendLog(msg);
            statusCallback.accept(false, "Simulated reading persisted (#" + reading.getId() + ").");
        });
    }

    @Override
    public void onSimulationStopped(String reason) {
        Platform.runLater(() -> {
            view.setRunningState(false, "");
            appendLog("[STOPPED] " + reason);
        });
    }

    @Override
    public void onSimulationError(String errorMessage) {
        Platform.runLater(() -> {
            appendLog("[ERROR] " + errorMessage);
            statusCallback.accept(false, errorMessage);
        });
    }
}
