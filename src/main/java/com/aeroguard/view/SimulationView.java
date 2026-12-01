package com.aeroguard.view;

import com.aeroguard.enums.SimulationScenario;
import com.aeroguard.model.Station;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Multithreaded Sensor Data Simulator screen powered by ScheduledExecutorService and polymorphic BaseSensor subclasses.
 */
public class SimulationView {

    private final VBox root;

    private final ComboBox<SimulationScenario> scenarioCombo;
    private final ComboBox<Station> stationCombo;
    private final Spinner<Integer> intervalSpinner;
    private final Spinner<Integer> maxReadingsSpinner;

    private final Button startButton;
    private final Button stopButton;
    private final Button singleTickButton;
    private final Button clearFeedButton;

    private final Label statusBadge;
    private final Label sessionCountLabel;
    private final Label scenarioDescLabel;
    private final ListView<String> telemetryFeedList;

    public SimulationView() {
        root = new VBox(14);
        root.setFillWidth(true);

        // Top Control Card
        VBox controlCard = new VBox(12);
        controlCard.getStyleClass().add("card");

        HBox headerRow = new HBox(12);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label("Multithreaded Sensor Telemetry Simulator (ScheduledExecutorService)");
        heading.getStyleClass().add("section-title");
        statusBadge = new Label("IDLE");
        statusBadge.getStyleClass().addAll("badge", "badge-sim-idle");
        sessionCountLabel = new Label("Session Generated: 0 readings");
        sessionCountLabel.getStyleClass().add("muted-label");
        headerRow.getChildren().addAll(heading, statusBadge, sessionCountLabel);

        Label infoNote = new Label(
                "All simulated readings invoke concrete BaseSensor.simulateConcentration() subclasses polymorphically, "
                        + "calculate CPCB AQI, trigger real database alerts if thresholds are crossed, and are explicitly tagged as [SIMULATED].");
        infoNote.getStyleClass().add("muted-label");
        infoNote.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        scenarioCombo = new ComboBox<>();
        scenarioCombo.getItems().addAll(SimulationScenario.values());
        scenarioCombo.setValue(SimulationScenario.NORMAL);
        scenarioCombo.setPrefWidth(230);

        stationCombo = new ComboBox<>();
        stationCombo.setPromptText("All Online Stations (Random Rotation)");
        stationCombo.setPrefWidth(260);

        intervalSpinner = new Spinner<>(2, 60, 5);
        intervalSpinner.setEditable(true);
        intervalSpinner.setPrefWidth(110);

        maxReadingsSpinner = new Spinner<>(0, 500, 10);
        maxReadingsSpinner.setEditable(true);
        maxReadingsSpinner.setPrefWidth(110);

        grid.add(new Label("Simulation Scenario:"), 0, 0);
        grid.add(scenarioCombo, 1, 0);
        grid.add(new Label("Target Station:"), 2, 0);
        grid.add(stationCombo, 3, 0);

        grid.add(new Label("Interval (seconds):"), 0, 1);
        grid.add(intervalSpinner, 1, 1);
        grid.add(new Label("Batch Limit (0 = continuous):"), 2, 1);
        grid.add(maxReadingsSpinner, 3, 1);

        scenarioDescLabel = new Label(SimulationScenario.NORMAL.getDescription());
        scenarioDescLabel.setStyle("-fx-text-fill: #0F766E; -fx-font-weight: 600;");
        scenarioDescLabel.setWrapText(true);

        startButton = new Button("Start Background Simulation");
        startButton.getStyleClass().add("btn-primary");

        stopButton = new Button("Stop Simulation");
        stopButton.getStyleClass().add("btn-danger");
        stopButton.setDisable(true);

        singleTickButton = new Button("Generate 1 Reading Now");
        singleTickButton.getStyleClass().add("btn-secondary");

        clearFeedButton = new Button("Clear Stream Log");
        clearFeedButton.getStyleClass().add("btn-secondary");

        HBox btnRow = new HBox(10, startButton, stopButton, singleTickButton, clearFeedButton);
        btnRow.setPadding(new Insets(4, 0, 0, 0));

        controlCard.getChildren().addAll(headerRow, infoNote, grid, scenarioDescLabel, new Separator(), btnRow);

        // Live Telemetry Stream Card
        VBox feedCard = new VBox(8);
        feedCard.getStyleClass().add("card");
        VBox.setVgrow(feedCard, Priority.ALWAYS);

        Label feedTitle = new Label("Live Simulated Telemetry Stream (Persisted to TiDB / MySQL)");
        feedTitle.getStyleClass().add("section-title");

        telemetryFeedList = new ListView<>();
        telemetryFeedList.setPlaceholder(new Label("Start simulation or click 'Generate 1 Reading Now' to observe live background readings."));
        VBox.setVgrow(telemetryFeedList, Priority.ALWAYS);

        feedCard.getChildren().addAll(feedTitle, telemetryFeedList);
        root.getChildren().addAll(controlCard, feedCard);
    }

    public void setRunningState(boolean running, String scenarioLabel) {
        statusBadge.getStyleClass().removeAll("badge-sim-running", "badge-sim-idle");
        if (running) {
            statusBadge.setText("RUNNING (" + scenarioLabel + ")");
            statusBadge.getStyleClass().add("badge-sim-running");
        } else {
            statusBadge.setText("IDLE");
            statusBadge.getStyleClass().add("badge-sim-idle");
        }
        startButton.setDisable(running);
        stopButton.setDisable(!running);
    }

    public VBox getRoot() { return root; }
    public ComboBox<SimulationScenario> getScenarioCombo() { return scenarioCombo; }
    public ComboBox<Station> getStationCombo() { return stationCombo; }
    public Spinner<Integer> getIntervalSpinner() { return intervalSpinner; }
    public Spinner<Integer> getMaxReadingsSpinner() { return maxReadingsSpinner; }
    public Button getStartButton() { return startButton; }
    public Button getStopButton() { return stopButton; }
    public Button getSingleTickButton() { return singleTickButton; }
    public Button getClearFeedButton() { return clearFeedButton; }
    public Label getSessionCountLabel() { return sessionCountLabel; }
    public Label getScenarioDescLabel() { return scenarioDescLabel; }
    public ListView<String> getTelemetryFeedList() { return telemetryFeedList; }
}
