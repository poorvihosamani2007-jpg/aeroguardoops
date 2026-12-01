package com.aeroguard.view;

import com.aeroguard.enums.StationStatus;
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
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;

/**
 * Monitoring Stations management view supporting search, status filtering,
 * Add/Edit/Delete CRUD, and station details inspection.
 */
public class StationView {

    private final HBox root;

    // Left: Search + Table
    private final TextField searchField;
    private final ComboBox<StationStatus> statusFilterCombo;
    private final Button searchButton;
    private final Button resetFilterButton;
    private final Button detailsButton;
    private final Button deleteButton;
    private final TableView<Station> stationTable;

    // Right: Form
    private final Label formHeading;
    private final TextField codeField;
    private final TextField nameField;
    private final TextField areaField;
    private final TextField zoneField;
    private final TextField cityField;
    private final TextField latField;
    private final TextField lngField;
    private final ComboBox<StationStatus> statusCombo;
    private final DatePicker installDatePicker;
    private final TextArea descriptionArea;
    private final Button saveButton;
    private final Button clearButton;
    private final Label feedbackLabel;

    public StationView() {
        root = new HBox(14);

        // Left Table Card
        VBox leftCard = new VBox(10);
        leftCard.getStyleClass().add("card");
        HBox.setHgrow(leftCard, Priority.ALWAYS);

        Label tableTitle = new Label("Monitoring Stations Network");
        tableTitle.getStyleClass().add("section-title");

        searchField = new TextField();
        searchField.setPromptText("Search by code, name, area, zone...");
        searchField.setPrefWidth(220);

        statusFilterCombo = new ComboBox<>(FXCollections.observableArrayList(StationStatus.values()));
        statusFilterCombo.setPromptText("All Statuses");

        searchButton = new Button("Filter");
        searchButton.getStyleClass().add("btn-primary");
        resetFilterButton = new Button("Reset");
        resetFilterButton.getStyleClass().add("btn-secondary");
        detailsButton = new Button("View Details");
        detailsButton.getStyleClass().add("btn-secondary");
        deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("btn-danger");

        HBox filterBar = new HBox(8, searchField, statusFilterCombo, searchButton, resetFilterButton, detailsButton, deleteButton);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        stationTable = new TableView<>();
        stationTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        stationTable.setPlaceholder(new Label("No monitoring stations match the filter."));
        VBox.setVgrow(stationTable, Priority.ALWAYS);

        TableColumn<Station, String> cCode = new TableColumn<>("Code");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStationCode()));
        TableColumn<Station, String> cName = new TableColumn<>("Station Name");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
        TableColumn<Station, String> cArea = new TableColumn<>("Area");
        cArea.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getArea()));
        TableColumn<Station, String> cZone = new TableColumn<>("Zone");
        cZone.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getZone()));
        TableColumn<Station, String> cStatus = new TableColumn<>("Status");
        cStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().getDisplayName()));
        TableColumn<Station, Number> cSensors = new TableColumn<>("Sensors");
        cSensors.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getSensorCount()));
        TableColumn<Station, String> cAqi = new TableColumn<>("Latest AQI");
        cAqi.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getLatestAqi() != null ? String.valueOf(d.getValue().getLatestAqi()) : "—"));
        TableColumn<Station, String> cInst = new TableColumn<>("Installed");
        cInst.setCellValueFactory(d -> new SimpleStringProperty(DateUtil.formatDate(d.getValue().getInstallationDate())));

        stationTable.getColumns().addAll(cCode, cName, cArea, cZone, cStatus, cSensors, cAqi, cInst);
        leftCard.getChildren().addAll(tableTitle, filterBar, stationTable);

        // Right CRUD Form Card
        VBox rightCard = new VBox(10);
        rightCard.getStyleClass().add("card");
        rightCard.setPrefWidth(360);
        rightCard.setMinWidth(330);

        formHeading = new Label("Add New Monitoring Station");
        formHeading.getStyleClass().add("section-title");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);

        codeField = new TextField();
        codeField.setPromptText("e.g., BLR-KOR-07");
        nameField = new TextField();
        nameField.setPromptText("Station display name");
        areaField = new TextField();
        areaField.setPromptText("Locality / Area");
        zoneField = new TextField();
        zoneField.setPromptText("e.g., Traffic Corridor");
        cityField = new TextField("Bengaluru");
        latField = new TextField();
        latField.setPromptText("12.9352");
        lngField = new TextField();
        lngField.setPromptText("77.6245");
        statusCombo = new ComboBox<>(FXCollections.observableArrayList(StationStatus.values()));
        statusCombo.setValue(StationStatus.ONLINE);
        statusCombo.setMaxWidth(Double.MAX_VALUE);
        installDatePicker = new DatePicker(LocalDate.now());
        installDatePicker.setMaxWidth(Double.MAX_VALUE);
        descriptionArea = new TextArea();
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);
        descriptionArea.setPromptText("Optional site notes...");

        grid.add(new Label("Station Code*:"), 0, 0); grid.add(codeField, 1, 0);
        grid.add(new Label("Station Name*:"), 0, 1); grid.add(nameField, 1, 1);
        grid.add(new Label("Area*:"), 0, 2); grid.add(areaField, 1, 2);
        grid.add(new Label("Zone Type*:"), 0, 3); grid.add(zoneField, 1, 3);
        grid.add(new Label("City:"), 0, 4); grid.add(cityField, 1, 4);
        grid.add(new Label("Latitude*:"), 0, 5); grid.add(latField, 1, 5);
        grid.add(new Label("Longitude*:"), 0, 6); grid.add(lngField, 1, 6);
        grid.add(new Label("Status*:"), 0, 7); grid.add(statusCombo, 1, 7);
        grid.add(new Label("Installed*:"), 0, 8); grid.add(installDatePicker, 1, 8);
        grid.add(new Label("Description:"), 0, 9); grid.add(descriptionArea, 1, 9);

        saveButton = new Button("Save Station");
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
    public ComboBox<StationStatus> getStatusFilterCombo() { return statusFilterCombo; }
    public Button getSearchButton() { return searchButton; }
    public Button getResetFilterButton() { return resetFilterButton; }
    public Button getDetailsButton() { return detailsButton; }
    public Button getDeleteButton() { return deleteButton; }
    public TableView<Station> getStationTable() { return stationTable; }
    public Label getFormHeading() { return formHeading; }
    public TextField getCodeField() { return codeField; }
    public TextField getNameField() { return nameField; }
    public TextField getAreaField() { return areaField; }
    public TextField getZoneField() { return zoneField; }
    public TextField getCityField() { return cityField; }
    public TextField getLatField() { return latField; }
    public TextField getLngField() { return lngField; }
    public ComboBox<StationStatus> getStatusCombo() { return statusCombo; }
    public DatePicker getInstallDatePicker() { return installDatePicker; }
    public TextArea getDescriptionArea() { return descriptionArea; }
    public Button getSaveButton() { return saveButton; }
    public Button getClearButton() { return clearButton; }
    public Label getFeedbackLabel() { return feedbackLabel; }
}
