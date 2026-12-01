package com.aeroguard.view;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.model.Station;
import com.aeroguard.util.DateUtil;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;

/**
 * Hardware Sensor management view displaying polymorphic BaseSensor subclasses,
 * battery health, station association, calibration trigger, and CRUD controls.
 */
public class SensorView {

    private final HBox root;

    // Left: Filter + Table
    private final TextField searchField;
    private final ComboBox<Station> filterStationCombo;
    private final ComboBox<SensorStatus> filterStatusCombo;
    private final Button filterButton;
    private final Button resetFilterButton;
    private final Button calibrateButton;
    private final Button detailsButton;
    private final Button deleteButton;
    private final TableView<BaseSensor> sensorTable;

    // Right: Form
    private final Label formHeading;
    private final ComboBox<Station> stationCombo;
    private final TextField codeField;
    private final TextField serialField;
    private final TextField modelField;
    private final ComboBox<SensorType> typeCombo;
    private final ComboBox<String> pollutantCombo;
    private final TextField unitField;
    private final ComboBox<SensorStatus> statusCombo;
    private final Spinner<Integer> batterySpinner;
    private final DatePicker installDatePicker;
    private final Button saveButton;
    private final Button clearButton;
    private final Label feedbackLabel;

    public SensorView() {
        root = new HBox(14);

        // Left Table Card
        VBox leftCard = new VBox(10);
        leftCard.getStyleClass().add("card");
        HBox.setHgrow(leftCard, Priority.ALWAYS);

        Label title = new Label("Sensor Inventory & Hardware Health");
        title.getStyleClass().add("section-title");

        searchField = new TextField();
        searchField.setPromptText("Search code, serial, model...");
        searchField.setPrefWidth(175);

        filterStationCombo = new ComboBox<>();
        filterStationCombo.setPromptText("All Stations");
        filterStationCombo.setPrefWidth(165);

        filterStatusCombo = new ComboBox<>(FXCollections.observableArrayList(SensorStatus.values()));
        filterStatusCombo.setPromptText("All Statuses");

        filterButton = new Button("Filter");
        filterButton.getStyleClass().add("btn-primary");
        resetFilterButton = new Button("Reset");
        resetFilterButton.getStyleClass().add("btn-secondary");

        HBox filterBar = new HBox(8, searchField, filterStationCombo, filterStatusCombo, filterButton, resetFilterButton);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        calibrateButton = new Button("Calibrate Selected");
        calibrateButton.getStyleClass().add("btn-warning");
        detailsButton = new Button("Inspect Hardware");
        detailsButton.getStyleClass().add("btn-secondary");
        deleteButton = new Button("Delete Sensor");
        deleteButton.getStyleClass().add("btn-danger");
        HBox actionBar = new HBox(8, calibrateButton, detailsButton, deleteButton);

        sensorTable = new TableView<>();
        sensorTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        sensorTable.setPlaceholder(new Label("No sensors registered yet."));
        VBox.setVgrow(sensorTable, Priority.ALWAYS);

        TableColumn<BaseSensor, String> cCode = new TableColumn<>("Code");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getSensorCode()));
        TableColumn<BaseSensor, String> cStation = new TableColumn<>("Station");
        cStation.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getStationName() != null ? d.getValue().getStationName() : ("#" + d.getValue().getStationId())));
        TableColumn<BaseSensor, String> cClass = new TableColumn<>("OOP Class");
        cClass.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getClass().getSimpleName()));
        TableColumn<BaseSensor, String> cPol = new TableColumn<>("Pollutant");
        cPol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getMeasuredPollutantCode()));
        TableColumn<BaseSensor, String> cModel = new TableColumn<>("Model");
        cModel.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getModelName()));
        TableColumn<BaseSensor, String> cStatus = new TableColumn<>("Status");
        cStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().getDisplayName()));
        TableColumn<BaseSensor, Number> cBat = new TableColumn<>("Battery %");
        cBat.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getBatteryLevel()));
        TableColumn<BaseSensor, String> cCal = new TableColumn<>("Last Calibrated");
        cCal.setCellValueFactory(d -> new SimpleStringProperty(DateUtil.formatShort(d.getValue().getLastCalibratedAt())));

        sensorTable.getColumns().addAll(cCode, cStation, cClass, cPol, cModel, cStatus, cBat, cCal);
        leftCard.getChildren().addAll(title, filterBar, actionBar, sensorTable);

        // Right CRUD Form Card
        VBox rightCard = new VBox(10);
        rightCard.getStyleClass().add("card");
        rightCard.setPrefWidth(365);
        rightCard.setMinWidth(330);

        formHeading = new Label("Register New Sensor");
        formHeading.getStyleClass().add("section-title");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);

        stationCombo = new ComboBox<>();
        stationCombo.setMaxWidth(Double.MAX_VALUE);
        codeField = new TextField();
        codeField.setPromptText("e.g., SNS-SLK-O3");
        serialField = new TextField();
        serialField.setPromptText("e.g., SN-O3-9941");
        modelField = new TextField();
        modelField.setPromptText("e.g., Aeroqual O3-Head");
        typeCombo = new ComboBox<>(FXCollections.observableArrayList(SensorType.values()));
        typeCombo.setValue(SensorType.PARTICULATE);
        typeCombo.setMaxWidth(Double.MAX_VALUE);

        pollutantCombo = new ComboBox<>(FXCollections.observableArrayList(
                "PM2_5", "PM10", "NO2", "SO2", "CO", "O3", "ALL"));
        pollutantCombo.setValue("PM2_5");
        pollutantCombo.setMaxWidth(Double.MAX_VALUE);

        unitField = new TextField("ug/m3");
        statusCombo = new ComboBox<>(FXCollections.observableArrayList(SensorStatus.values()));
        statusCombo.setValue(SensorStatus.ONLINE);
        statusCombo.setMaxWidth(Double.MAX_VALUE);

        batterySpinner = new Spinner<>(0, 100, 95);
        batterySpinner.setEditable(true);
        batterySpinner.setMaxWidth(Double.MAX_VALUE);

        installDatePicker = new DatePicker(LocalDate.now());
        installDatePicker.setMaxWidth(Double.MAX_VALUE);

        grid.add(new Label("Station*:"), 0, 0); grid.add(stationCombo, 1, 0);
        grid.add(new Label("Sensor Code*:"), 0, 1); grid.add(codeField, 1, 1);
        grid.add(new Label("Serial No.*:"), 0, 2); grid.add(serialField, 1, 2);
        grid.add(new Label("Model Name*:"), 0, 3); grid.add(modelField, 1, 3);
        grid.add(new Label("Sensor Type*:"), 0, 4); grid.add(typeCombo, 1, 4);
        grid.add(new Label("Pollutant*:"), 0, 5); grid.add(pollutantCombo, 1, 5);
        grid.add(new Label("Unit*:"), 0, 6); grid.add(unitField, 1, 6);
        grid.add(new Label("Status*:"), 0, 7); grid.add(statusCombo, 1, 7);
        grid.add(new Label("Battery (%):"), 0, 8); grid.add(batterySpinner, 1, 8);
        grid.add(new Label("Installed*:"), 0, 9); grid.add(installDatePicker, 1, 9);

        saveButton = new Button("Save Sensor");
        saveButton.getStyleClass().add("btn-primary");
        clearButton = new Button("New / Clear");
        clearButton.getStyleClass().add("btn-secondary");

        HBox btnRow = new HBox(8, saveButton, clearButton);
        feedbackLabel = new Label();
        feedbackLabel.setWrapText(true);

        rightCard.getChildren().addAll(formHeading, grid, btnRow, feedbackLabel);
        root.getChildren().addAll(leftCard, rightCard);
    }

    public HBox getRoot() { return root; }
    public TextField getSearchField() { return searchField; }
    public ComboBox<Station> getFilterStationCombo() { return filterStationCombo; }
    public ComboBox<SensorStatus> getFilterStatusCombo() { return filterStatusCombo; }
    public Button getFilterButton() { return filterButton; }
    public Button getResetFilterButton() { return resetFilterButton; }
    public Button getCalibrateButton() { return calibrateButton; }
    public Button getDetailsButton() { return detailsButton; }
    public Button getDeleteButton() { return deleteButton; }
    public TableView<BaseSensor> getSensorTable() { return sensorTable; }
    public Label getFormHeading() { return formHeading; }
    public ComboBox<Station> getStationCombo() { return stationCombo; }
    public TextField getCodeField() { return codeField; }
    public TextField getSerialField() { return serialField; }
    public TextField getModelField() { return modelField; }
    public ComboBox<SensorType> getTypeCombo() { return typeCombo; }
    public ComboBox<String> getPollutantCombo() { return pollutantCombo; }
    public TextField getUnitField() { return unitField; }
    public ComboBox<SensorStatus> getStatusCombo() { return statusCombo; }
    public Spinner<Integer> getBatterySpinner() { return batterySpinner; }
    public DatePicker getInstallDatePicker() { return installDatePicker; }
    public Button getSaveButton() { return saveButton; }
    public Button getClearButton() { return clearButton; }
    public Label getFeedbackLabel() { return feedbackLabel; }
}
