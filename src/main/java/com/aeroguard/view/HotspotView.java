package com.aeroguard.view;

import com.aeroguard.model.HotspotEntry;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Pollution Hotspot Detection screen backed by PriorityQueue risk scoring.
 */
public class HotspotView {

    private final VBox root;
    private final DatePicker fromDatePicker;
    private final DatePicker toDatePicker;
    private final Button analyzeButton;

    private final Label topHotspotTitleLabel;
    private final Label topHotspotDetailLabel;
    private final Label thresholdInfoLabel;

    private final TableView<HotspotEntry> hotspotTable;
    private final BarChart<String, Number> riskChart;

    public HotspotView() {
        root = new VBox(12);
        root.setFillWidth(true);

        HBox filterBar = new HBox(10);
        filterBar.getStyleClass().add("card");
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setPadding(new Insets(10, 14, 10, 14));

        fromDatePicker = new DatePicker();
        fromDatePicker.setPromptText("From date");
        toDatePicker = new DatePicker();
        toDatePicker.setPromptText("To date");
        analyzeButton = new Button("Rank Hotspots");
        analyzeButton.getStyleClass().add("btn-primary");

        thresholdInfoLabel = new Label("Ranked via Java PriorityQueue: 40% Latest AQI + 35% Mean AQI + 25% Peak AQI + Exceedance Bonus");
        thresholdInfoLabel.getStyleClass().add("muted-label");

        filterBar.getChildren().addAll(
                new Label("Window:"), fromDatePicker, toDatePicker, analyzeButton, thresholdInfoLabel);

        // Top Hotspot Spotlight Card
        VBox topCard = new VBox(6);
        topCard.getStyleClass().add("card");
        topCard.setStyle("-fx-border-color: #DC2626 #E2E8F0 #E2E8F0 #E2E8F0; -fx-border-width: 3 1 1 1;");
        Label spotlightHeading = new Label("PRIORITY #1 POLLUTION HOTSPOT");
        spotlightHeading.getStyleClass().add("kpi-label");
        topHotspotTitleLabel = new Label("Loading hotspot analysis...");
        topHotspotTitleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #B91C1C;");
        topHotspotDetailLabel = new Label();
        topHotspotDetailLabel.setWrapText(true);
        topCard.getChildren().addAll(spotlightHeading, topHotspotTitleLabel, topHotspotDetailLabel);

        // Table + Risk BarChart side-by-side
        HBox mainRow = new HBox(12);
        VBox.setVgrow(mainRow, Priority.ALWAYS);

        VBox tableCard = new VBox(8);
        tableCard.getStyleClass().add("card");
        HBox.setHgrow(tableCard, Priority.ALWAYS);
        Label tblTitle = new Label("PriorityQueue Hotspot Risk Ranking");
        tblTitle.getStyleClass().add("section-title");
        hotspotTable = buildTable();
        VBox.setVgrow(hotspotTable, Priority.ALWAYS);
        tableCard.getChildren().addAll(tblTitle, hotspotTable);

        VBox chartCard = new VBox(8);
        chartCard.getStyleClass().add("card");
        chartCard.setPrefWidth(410);
        Label cTitle = new Label("Composite Risk Score by Station");
        cTitle.getStyleClass().add("section-title");
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setLabel("Risk Score");
        riskChart = new BarChart<>(x, y);
        riskChart.setAnimated(false);
        riskChart.setLegendVisible(false);
        VBox.setVgrow(riskChart, Priority.ALWAYS);
        chartCard.getChildren().addAll(cTitle, riskChart);

        mainRow.getChildren().addAll(tableCard, chartCard);
        root.getChildren().addAll(filterBar, topCard, mainRow);
    }

    @SuppressWarnings("unchecked")
    private TableView<HotspotEntry> buildTable() {
        TableView<HotspotEntry> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<HotspotEntry, String> rankCol = new TableColumn<>("Rank");
        rankCol.setCellValueFactory(c -> new SimpleStringProperty("#" + c.getValue().getRank()));

        TableColumn<HotspotEntry, String> stCol = new TableColumn<>("Station");
        stCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStation().getStationCode() + " - " + c.getValue().getStation().getName()));

        TableColumn<HotspotEntry, String> zoneCol = new TableColumn<>("Zone");
        zoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStation().getZone()));

        TableColumn<HotspotEntry, String> latestCol = new TableColumn<>("Latest AQI");
        latestCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getLatestAqi())));

        TableColumn<HotspotEntry, String> avgCol = new TableColumn<>("Avg AQI");
        avgCol.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getAvgAqi())));

        TableColumn<HotspotEntry, String> peakCol = new TableColumn<>("Peak AQI");
        peakCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getPeakAqi())));

        TableColumn<HotspotEntry, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getLabel()));

        TableColumn<HotspotEntry, String> domCol = new TableColumn<>("Dominant");
        domCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDominantPollutant().getDisplayName()));

        TableColumn<HotspotEntry, String> excCol = new TableColumn<>("Exceedances");
        excCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getExceedanceCount())));

        TableColumn<HotspotEntry, String> riskCol = new TableColumn<>("Risk Score");
        riskCol.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getRiskScore())));

        table.getColumns().addAll(rankCol, stCol, zoneCol, latestCol, avgCol, peakCol, catCol, domCol, excCol, riskCol);
        return table;
    }

    public VBox getRoot() { return root; }
    public DatePicker getFromDatePicker() { return fromDatePicker; }
    public DatePicker getToDatePicker() { return toDatePicker; }
    public Button getAnalyzeButton() { return analyzeButton; }
    public Label getTopHotspotTitleLabel() { return topHotspotTitleLabel; }
    public Label getTopHotspotDetailLabel() { return topHotspotDetailLabel; }
    public Label getThresholdInfoLabel() { return thresholdInfoLabel; }
    public TableView<HotspotEntry> getHotspotTable() { return hotspotTable; }
    public BarChart<String, Number> getRiskChart() { return riskChart; }
}
