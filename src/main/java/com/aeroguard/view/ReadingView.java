package com.aeroguard.view;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.util.DateUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pollution Readings screen: filterable database ledger + Add/Edit Reading form with live CPCB AQI preview.
 */
public class ReadingView {

    private final VBox root;

    // Filters
    private final ComboBox<Station> filterStationCombo;
    private final ComboBox<PollutantType> filterPollutantCombo;
    private final ComboBox<DataSourceType> filterSourceCombo;
    private final DatePicker filterFromDate;
    private final DatePicker filterToDate;
    private final Button applyFilterButton;
    private final Button clearFilterButton;

    // Table
    private final TableView<Reading> readingTable;

    // Form
    private final Label formTitleLabel;
    private final ComboBox<Station> stationCombo;
    private final ComboBox<BaseSensor> sensorCombo;
    private final TextField pm25Field;
    private final TextField pm10Field;
    private final TextField no2Field;
    private final TextField so2Field;
    private final TextField coField;
    private final TextField o3Field;
    private final TextField tempField;
    private final TextField humidityField;
    private final TextField recordedAtField;
    private final Label aqiPreviewLabel;

    private final Button previewAqiButton;
    private final Button saveButton;
    private final Button newButton;
    private final Button deleteButton;
    private final Label formFeedbackLabel;

    public ReadingView() {
        root = new VBox(12);
        root.setFillWidth(true);

        // Filter Bar
        HBox filterBar = new HBox(8);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getStyleClass().add("card");
        filterBar.setPadding(new Insets(10, 14, 10, 14));

        filterStationCombo = new ComboBox<>();
        filterStationCombo.setPromptText("All Stations");
        filterStationCombo.setPrefWidth(190);

        filterPollutantCombo = new ComboBox<>();
        filterPollutantCombo.setPromptText("All Pollutants");
        filterPollutantCombo.getItems().add(null);
        filterPollutantCombo.getItems().addAll(PollutantType.values());
        filterPollutantCombo.setPrefWidth(130);

        filterSourceCombo = new ComboBox<>();
        filterSourceCombo.setPromptText("All Sources");
        filterSourceCombo.getItems().add(null);
        filterSourceCombo.getItems().addAll(DataSourceType.values());
        filterSourceCombo.setPrefWidth(120);

        filterFromDate = new DatePicker();
        filterFromDate.setPromptText("From date");
        filterFromDate.setPrefWidth(125);

        filterToDate = new DatePicker();
        filterToDate.setPromptText("To date");
        filterToDate.setPrefWidth(125);

        applyFilterButton = new Button("Filter");
        applyFilterButton.getStyleClass().add("btn-primary");
        clearFilterButton = new Button("Reset");
        clearFilterButton.getStyleClass().add("btn-secondary");

        filterBar.getChildren().addAll(
                filterStationCombo, filterPollutantCombo, filterSourceCombo,
                filterFromDate, filterToDate, applyFilterButton, clearFilterButton);

        // Main Split
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.66);
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox tableCard = new VBox(8);
        tableCard.getStyleClass().add("card");
        Label tableTitle = new Label("Pollution Readings Ledger (Live TiDB / MySQL)");
        tableTitle.getStyleClass().add("section-title");
        readingTable = buildTable();
        VBox.setVgrow(readingTable, Priority.ALWAYS);
        tableCard.getChildren().addAll(tableTitle, readingTable);

        // Right Form Card
        VBox formCard = new VBox(10);
        formCard.getStyleClass().add("card");
        formCard.setMinWidth(350);

        formTitleLabel = new Label("Record New Pollution Reading");
        formTitleLabel.getStyleClass().add("section-title");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);

        stationCombo = new ComboBox<>();
        stationCombo.setMaxWidth(Double.MAX_VALUE);
        sensorCombo = new ComboBox<>();
        sensorCombo.setPromptText("Optional linked sensor");
        sensorCombo.setMaxWidth(Double.MAX_VALUE);

        pm25Field = new TextField();
        pm25Field.setPromptText("0 - 1000");
        pm10Field = new TextField();
        pm10Field.setPromptText("0 - 1500");
        no2Field = new TextField();
        no2Field.setPromptText("0 - 1000");
        so2Field = new TextField();
        so2Field.setPromptText("0 - 2000");
        coField = new TextField();
        coField.setPromptText("0 - 100");
        o3Field = new TextField();
        o3Field.setPromptText("0 - 1000");
        tempField = new TextField("26.5");
        humidityField = new TextField("58.0");
        recordedAtField = new TextField();
        recordedAtField.setPromptText("YYYY-MM-DD HH:MM (blank = now)");

        int r = 0;
        grid.add(new Label("Station *"), 0, r);
        grid.add(stationCombo, 1, r++, 3, 1);
        grid.add(new Label("Sensor"), 0, r);
        grid.add(sensorCombo, 1, r++, 3, 1);

        grid.add(new Label("PM2.5 (µg/m³)"), 0, r);
        grid.add(pm25Field, 1, r);
        grid.add(new Label("PM10 (µg/m³)"), 2, r);
        grid.add(pm10Field, 3, r++);

        grid.add(new Label("NO2 (µg/m³)"), 0, r);
        grid.add(no2Field, 1, r);
        grid.add(new Label("SO2 (µg/m³)"), 2, r);
        grid.add(so2Field, 3, r++);

        grid.add(new Label("CO (mg/m³)"), 0, r);
        grid.add(coField, 1, r);
        grid.add(new Label("O3 (µg/m³)"), 2, r);
        grid.add(o3Field, 3, r++);

        grid.add(new Label("Temp (°C)"), 0, r);
        grid.add(tempField, 1, r);
        grid.add(new Label("Humidity (%)"), 2, r);
        grid.add(humidityField, 3, r++);

        grid.add(new Label("Timestamp"), 0, r);
        grid.add(recordedAtField, 1, r++, 3, 1);

        aqiPreviewLabel = new Label("Enter pollutant values and click Preview AQI or Save.");
        aqiPreviewLabel.setWrapText(true);
        aqiPreviewLabel.setStyle("-fx-background-color: #F1F5F9; -fx-padding: 8 10; -fx-background-radius: 8; -fx-font-weight: 600;");

        previewAqiButton = new Button("Preview AQI");
        previewAqiButton.getStyleClass().add("btn-secondary");
        saveButton = new Button("Save Reading");
        saveButton.getStyleClass().add("btn-primary");
        newButton = new Button("New / Clear");
        newButton.getStyleClass().add("btn-secondary");
        deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("btn-danger");
        deleteButton.setDisable(true);

        HBox actions1 = new HBox(8, previewAqiButton, saveButton);
        HBox actions2 = new HBox(8, newButton, new Region(), deleteButton);
        HBox.setHgrow(actions2.getChildren().get(1), Priority.ALWAYS);

        formFeedbackLabel = new Label();
        formFeedbackLabel.setWrapText(true);

        formCard.getChildren().addAll(
                formTitleLabel, grid, aqiPreviewLabel, new Separator(), actions1, actions2, formFeedbackLabel);

        split.getItems().addAll(tableCard, formCard);
        root.getChildren().addAll(filterBar, split);
    }

    @SuppressWarnings("unchecked")
    private TableView<Reading> buildTable() {
        TableView<Reading> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Reading, String> timeCol = new TableColumn<>("Recorded At");
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatShort(c.getValue().getRecordedAt())));

        TableColumn<Reading, String> stCol = new TableColumn<>("Station");
        stCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStationName() != null ? c.getValue().getStationName() : ("#" + c.getValue().getStationId())));

        TableColumn<Reading, String> aqiCol = new TableColumn<>("AQI");
        aqiCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getAqiValue())));

        TableColumn<Reading, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAqiCategory().getLabel()));

        TableColumn<Reading, String> domCol = new TableColumn<>("Dominant");
        domCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDominantPollutant().getDisplayName()));

        TableColumn<Reading, String> pm25Col = new TableColumn<>("PM2.5");
        pm25Col.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getPm25())));

        TableColumn<Reading, String> pm10Col = new TableColumn<>("PM10");
        pm10Col.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getPm10())));

        TableColumn<Reading, String> no2Col = new TableColumn<>("NO2");
        no2Col.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getNo2())));

        TableColumn<Reading, String> srcCol = new TableColumn<>("Source");
        srcCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDataSource().getLabel()));

        table.getColumns().addAll(timeCol, stCol, aqiCol, catCol, domCol, pm25Col, pm10Col, no2Col, srcCol);
        return table;
    }

    public VBox getRoot() { return root; }
    public ComboBox<Station> getFilterStationCombo() { return filterStationCombo; }
    public ComboBox<PollutantType> getFilterPollutantCombo() { return filterPollutantCombo; }
    public ComboBox<DataSourceType> getFilterSourceCombo() { return filterSourceCombo; }
    public DatePicker getFilterFromDate() { return filterFromDate; }
    public DatePicker getFilterToDate() { return filterToDate; }
    public Button getApplyFilterButton() { return applyFilterButton; }
    public Button getClearFilterButton() { return clearFilterButton; }
    public TableView<Reading> getReadingTable() { return readingTable; }
    public Label getFormTitleLabel() { return formTitleLabel; }
    public ComboBox<Station> getStationCombo() { return stationCombo; }
    public ComboBox<BaseSensor> getSensorCombo() { return sensorCombo; }
    public TextField getPm25Field() { return pm25Field; }
    public TextField getPm10Field() { return pm10Field; }
    public TextField getNo2Field() { return no2Field; }
    public TextField getSo2Field() { return so2Field; }
    public TextField getCoField() { return coField; }
    public TextField getO3Field() { return o3Field; }
    public TextField getTempField() { return tempField; }
    public TextField getHumidityField() { return humidityField; }
    public TextField getRecordedAtField() { return recordedAtField; }
    public Label getAqiPreviewLabel() { return aqiPreviewLabel; }
    public Button getPreviewAqiButton() { return previewAqiButton; }
    public Button getSaveButton() { return saveButton; }
    public Button getNewButton() { return newButton; }
    public Button getDeleteButton() { return deleteButton; }
    public Label getFormFeedbackLabel() { return formFeedbackLabel; }
}
